package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import java.util.*;

/** Single arbitration authority. Physical feasibility and critical remedies precede preferences. */
public final class ActionArbiter {
  private final BrainProfile.InfluenceCurve curve;
  public ActionArbiter() { this(BrainProfile.InfluenceCurve.REFERENCE); }
  public ActionArbiter(BrainProfile.InfluenceCurve curve) { this.curve = Objects.requireNonNull(curve); }
  /**
   * All three values use the same predicted normalized action-value domain. Instinct/deliberation
   * are [0,1]; the subconscious value is a signed contextual adjustment [-1,1]. Raw oxygen,
   * temperature, seconds, reward counts or objective-risk measurements are not accepted as scores.
   */
  public record Proposal(
      UtilityEngine.ActionProposal action,
      double instinctiveValue,
      double deliberativeValue,
      double subconsciousValue) {
    public Proposal {
      Objects.requireNonNull(action);
      if (action.action().isBlank()) throw new IllegalArgumentException("Empty proposed action");
      value(instinctiveValue, 0, 1);
      value(deliberativeValue, 0, 1);
      value(subconsciousValue, -1, 1);
    }

    public Proposal modulated(double value) {
      return new Proposal(action, instinctiveValue, deliberativeValue, value);
    }
  }

  public enum Status { SELECTED, NO_FEASIBLE_ACTION }
  public record Resolution(
      Status status,
      UtilityEngine.Selection selection,
      Optional<InstinctSignals.Signal> emergency,
      String reason,
      List<UtilityEngine.Scored> evaluations) {
    public Resolution { evaluations = List.copyOf(evaluations); }
  }

  public Resolution resolve(
      DecisionContext context, InstinctSignals instincts, List<Proposal> proposals,
      UtilityEngine.Policy policy) {
    Objects.requireNonNull(context);
    return resolve(context.profile(), instincts.retainCriticalFrom(context.observations().physiology()),
        proposals, context.commitment(), context.biology().simulationTime(), policy);
  }

  /** Minimal adapters have no target memory/world sample; they still use this sole authority. */
  public Resolution resolve(BrainProfile profile, InstinctSignals instincts, List<Proposal> proposals,
      UtilityEngine.Commitment commitment, long now, UtilityEngine.Policy policy) {
    Objects.requireNonNull(profile);
    Objects.requireNonNull(instincts);
    Objects.requireNonNull(commitment);
    Objects.requireNonNull(policy);
    var emergency = instincts.emergency();
    var weights = profile.weights(curve);
    var scored = new ArrayList<UtilityEngine.Scored>(proposals.size());
    for (var proposal : proposals) {
      var action = proposal.action();
      boolean responds = emergency.isEmpty()
          || emergency.get().responseActions().contains(action.action());
      boolean viable = action.allowed() && responds;
      // A provider cannot give itself critical authority by setting a raw hardInterrupt flag.
      var prepared = new UtilityEngine.ActionProposal(action.action(), action.target(), action.category(),
          action.expectedBenefit(), action.perceivedCost(), action.perceivedRisk(), action.distance(),
          action.handling(), action.switching(), action.profile(), viable,
          !responds ? "Does not address the critical physical hazard" : action.gate(),
          viable && emergency.isPresent());
      // The subconscious supplies a signed modifier, not a third action-value vote.
      // A zero modifier is neutral: do not shrink ordinary action values merely because
      // the consciousness profile reserves more influence for memories.
      double active = weights.instinctive() + weights.deliberative();
      double base = active > 0
          ? (weights.instinctive() * proposal.instinctiveValue()
              + weights.deliberative() * proposal.deliberativeValue()) / active
          : 0;
      double modifier = weights.subconscious() * proposal.subconsciousValue();
      double score = UtilityEngine.unit(base + modifier);
      boolean incumbent = commitment.matches(prepared);
      boolean eligible = viable && (emergency.isPresent()
          || score >= (incumbent ? policy.abortThreshold() : policy.startThreshold()));
      scored.add(new UtilityEngine.Scored(prepared, base, modifier, 0, score, eligible,
          viable ? eligible ? "" : "below threshold" : prepared.gate()));
    }
    var selection = UtilityEngine.select(scored, commitment, policy, now);
    return new Resolution(selection.chosen() == null ? Status.NO_FEASIBLE_ACTION : Status.SELECTED,
        selection, emergency,
        selection.chosen() != null ? selection.reason()
            : emergency.isPresent() ? "No physically feasible response to the critical hazard"
            : "No eligible action", List.copyOf(scored));
  }

  private static void value(double value, double min, double max) {
    if (!Double.isFinite(value) || value < min || value > max)
      throw new IllegalArgumentException("Action value outside its normalized domain");
  }
}
