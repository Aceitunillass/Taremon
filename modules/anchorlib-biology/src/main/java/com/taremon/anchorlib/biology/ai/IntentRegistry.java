package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.ai.*;
import java.util.*;

/** One bounded pipeline for all individual species; providers propose, executors never rescore. */
public final class IntentRegistry<C> {
  public static final DecisionTelemetry TELEMETRY = new DecisionTelemetry();

  @FunctionalInterface
  public interface Provider<C> {
    List<NormalizedUtility.Candidate> candidates(BiologicalOrganism organism, C context);
  }

  @FunctionalInterface
  public interface ContextAdapter {
    DecisionScope capture(BiologicalOrganism organism, DecisionContext.BiologicalInputs inputs);
  }

  private final LinkedHashMap<String, Provider<C>> providers = new LinkedHashMap<>();
  private ContextAdapter brainContext;

  /** Explicit host opt-in. No profile/dimension fallback is guessed by the Biology library. */
  public IntentRegistry<C> withBrainContext(ContextAdapter adapter) {
    if (brainContext != null) throw new IllegalStateException("Brain adapter already configured");
    brainContext = Objects.requireNonNull(adapter);
    return this;
  }

  public IntentRegistry<C> register(String id, Provider<C> provider) {
    if (providers.putIfAbsent(id, Objects.requireNonNull(provider)) != null)
      throw new IllegalArgumentException("Duplicate intent provider " + id);
    return this;
  }

  public NormalizedUtility.Decision decide(BiologicalOrganism organism, C context) {
    long started = System.nanoTime();
    var inputs = organism.decisionInputs();
    var snapshot = inputs.biology();
    var supplied = new ArrayList<NormalizedUtility.Candidate>();
    for (var provider : providers.values()) supplied.addAll(provider.candidates(organism, context));
    var capabilities = inputs.capabilities();
    for (int i = 0; i < supplied.size(); i++)
      supplied.set(i, CapabilityRequirements.apply(supplied.get(i), capabilities));
    boolean foodHere = LifeGoalRisk.foodAvailable(supplied);
    for (int i = 0; i < supplied.size(); i++)
      supplied.set(i, LifeGoalRisk.adapt(supplied.get(i), inputs, foodHere));
    if (organism.ecologicalRate() > 0)
      com.taremon.anchorlib.biology.extension.BiologyExtensions.sample(
          snapshot.organismId(), inputs.learning());
    for (int i = 0; i < supplied.size(); i++) {
      var c = supplied.get(i);
      if (c.allowed() && c.action().equals("SOCIAL")) {
        try {
          double information =
              com.taremon.anchorlib.biology.extension.BiologyExtensions.informationValue(
                  snapshot.organismId(),
                  java.util.UUID.fromString(c.target()),
                  inputs.learning());
          if (foodHere) information *= .25;
          if (information > .2) supplied.set(i, c.information(.35 + .6 * information));
        } catch (IllegalArgumentException ignored) {
        }
      }
    }
    var scope = brainContext == null ? null : Objects.requireNonNull(brainContext.capture(organism, inputs));
    if (scope != null && !scope.profile().morphId().equals(organism.morph().id()))
      throw new IllegalArgumentException("Decision profile must match the organism's morph");
    if (scope == null) organism.decisionState().adaptation.scope(organism.anchorId());
    else organism.decisionState().adaptation.scope(scope.anchorId(), scope.dimensionId());
    return ActionContinuation.apply(
        organism.decisionState(), snapshot,
        select(snapshot, organism.decisionState(), organism.orderedLifeGoals(), supplied, started, inputs, scope));
  }

  public static NormalizedUtility.Decision select(
      BiologicalSnapshot snapshot,
      BiologicalDecisionState state,
      boolean orderedLifeGoals,
      List<NormalizedUtility.Candidate> supplied) {
    return select(snapshot, state, orderedLifeGoals, new ArrayList<>(supplied), System.nanoTime(), null, null);
  }

  /** Explicit scoped entry for organisms whose physiology already supplied a custom sample. */
  public static NormalizedUtility.Decision select(DecisionContext.BiologicalInputs inputs,
      DecisionScope scope, BiologicalDecisionState state, List<NormalizedUtility.Candidate> supplied) {
    Objects.requireNonNull(inputs); Objects.requireNonNull(scope);
    state.adaptation.scope(scope.anchorId(), scope.dimensionId());
    return select(inputs.biology(), state, false, new ArrayList<>(supplied), System.nanoTime(), inputs, scope);
  }

  private static NormalizedUtility.Decision select(
      BiologicalSnapshot snapshot,
      BiologicalDecisionState state,
      boolean orderedLifeGoals,
      ArrayList<NormalizedUtility.Candidate> supplied,
      long started,
      DecisionContext.BiologicalInputs inputs,
      DecisionScope scope) {
    var commitment = state.commitment;
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    var counts = new HashMap<String, Integer>();
    for (int i = 0; i < supplied.size(); i++) {
      var c = supplied.get(i);
      if (scope == null && c.action().equals("INVESTIGATE")
          && TargetKey.parse(c.target()) instanceof TargetKey.EntityTarget entity) {
        double novelty = state.habituation.novelty(entity.id(), snapshot.simulationTime());
        supplied.set(
            i,
            new NormalizedUtility.Candidate(
                c.action(),
                c.target(),
                c.need(),
                c.benefit(),
                c.urgency() * novelty,
                c.energyCost(),
                c.risk(),
                c.distance(),
                c.handling(),
                c.switching(),
                c.allowed(),
                c.gate(),
                c.profile(),
                c.category(),
                c.ambient(),
                c.hardInterrupt(),
                c.circadianPhase(),
                c.circadianAffinity(),
                c.circadianMultiplier()));
      }
    }
    // Exact duplicate offers must not occupy multiple family/global budget slots.
    // Preserve distinct scores, gates and metadata for the same target/action.
    var unique = new LinkedHashSet<>(supplied);
    if (unique.size() != supplied.size()) {
      supplied.clear();
      supplied.addAll(unique);
    }
    if (scope != null) state.adaptation.memoryMode(scope.profile().memoryMode());
    state.adaptation.observe(snapshot, state.commitment);
    var preview = new java.util.IdentityHashMap<NormalizedUtility.Candidate, Double>();
    for (var c : supplied) {
      preview.put(
          c,
          NormalizedUtility.preview(c, snapshot.genome())
              + (interrupt(scope, c)
                  ? 0
                  : state.adaptation.modifier(
                      c.action(), TargetKey.parse(c.target()), snapshot, c.urgency())));
    }
    supplied.sort(
        Comparator.<NormalizedUtility.Candidate>comparingInt(
                c ->
                    !c.allowed()
                            || state.failures.blocked(
                                TargetKey.parse(c.target()), snapshot.simulationTime())
                        ? 3
                        : interrupt(scope, c)
                            ? 0
                            : commitment.action().equals(c.action())
                                    && commitment.target().equals(TargetKey.parse(c.target()))
                                ? 1
                                : 2)
            .thenComparingDouble(c -> -preview.get(c)));
    for (var c : supplied) {
      if (candidates.size() >= DecisionBudget.MAX_PROPOSALS) break;
      if (counts.getOrDefault(c.action(), 0) >= DecisionBudget.MAX_PER_FAMILY) continue;
      counts.merge(c.action(), 1, Integer::sum);
      candidates.add(c);
    }
    state.decisions++;
    var decision = scope != null
        ? TribrainDecision.decide(inputs, scope, state, candidates)
        : NormalizedUtility.decide(
            candidates,
            snapshot.genome(),
            state.commitment,
            snapshot.organismId(),
            snapshot.simulationTime(),
            state.failures,
            orderedLifeGoals,
            state.adaptation,
            snapshot);
    TELEMETRY.decision(System.nanoTime() - started, candidates.size(), 0);
    return decision;
  }

  private static boolean interrupt(DecisionScope scope, NormalizedUtility.Candidate candidate) {
    return scope == null ? candidate.hardInterrupt()
        : scope.physiology().emergency()
            .map(s -> s.responseActions().contains(candidate.action())).orElse(false);
  }

  /** Physical preflight can try two ranked alternatives. The caller shares a one-path budget. */
  public NormalizedUtility.Evaluation execute(
      BiologicalOrganism organism,
      NormalizedUtility.Decision decision,
      java.util.function.Function<NormalizedUtility.Candidate, String> preflight,
      java.util.function.Predicate<NormalizedUtility.Candidate> executor) {
    return execute(
        organism.decisionState(),
        organism.ecologicalId(),
        (long) organism.ecologicalTime(),
        decision,
        preflight,
        executor);
  }

  public static NormalizedUtility.Evaluation execute(
      BiologicalDecisionState state,
      java.util.UUID id,
      long now,
      NormalizedUtility.Decision decision,
      java.util.function.Function<NormalizedUtility.Candidate, String> preflight,
      java.util.function.Predicate<NormalizedUtility.Candidate> executor) {
    var selectionSource = state.commitment;
    if (decision.chosen() == null) {
      state.accept(null, now);
      return null;
    }
    var ordered = new ArrayList<NormalizedUtility.Evaluation>();
    if (decision.chosen() != null) ordered.add(decision.chosen());
    decision.evaluations().stream()
        .filter(e -> e.eligible() && e != decision.chosen())
        .sorted(
            Comparator.<NormalizedUtility.Evaluation>comparingInt(
                    e ->
                        e.candidate().hardInterrupt()
                            ? 0
                            : e.candidate().category().equals("SURVIVAL_TRANSIT") ? 1 : 2)
                .thenComparing(
                    Comparator.comparingDouble(NormalizedUtility.Evaluation::score).reversed()))
        .forEach(ordered::add);
    int attempts = 0;
    var attempted = new HashSet<NormalizedUtility.Candidate>();
    for (var e : ordered) {
      // Compatibility callers may supply an externally assembled decision.
      // Never spend a second physical attempt on an identical rejected offer.
      if (!e.eligible() || !e.candidate().allowed() || !attempted.add(e.candidate())) continue;
      if (state.failures.blocked(TargetKey.parse(e.candidate().target()), now)) {
        e.diagnostics().addProperty("preflight", "target failure cooldown");
        continue;
      }
      if (attempts++ >= DecisionBudget.MAX_ATTEMPTS) break;
      String result = preflight.apply(e.candidate());
      e.diagnostics().addProperty("preflight", result);
      if (state.commitment != selectionSource) return null;
      if (result.equals("READY")) {
        var previous = state.commitment;
        state.accept(e, now);
        var accepted = state.commitment;
        if (executor.test(e.candidate())) {
          if (state.commitment != accepted) return null;
          if (!state.commitment.action().isEmpty()) return e;
        } else if (state.commitment == accepted) state.commitment = previous;
        else return null;
      }
      if (!result.equals("READY"))
        state.outcome(
            new ActionOutcome(
                e.candidate().action(),
                TargetKey.parse(e.candidate().target()),
                result.equals("NO_ROUTE")
                    ? ActionOutcome.Kind.FAIL_ROUTE
                    : ActionOutcome.Kind.STALE,
                0,
                0,
                0,
                0,
                result),
            now,
            id);
    }
    // The previous task cannot keep running after its critical remedy proved unavailable.
    if (decision.emergency() != null && state.commitment == selectionSource) state.accept(null, now);
    return null;
  }
}
