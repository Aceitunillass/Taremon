package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.google.gson.*;
import java.util.*;

/** Biology adapter to Core's single scoring/selection engine. Contains no generic ranking formula. */
public final class NormalizedUtility {
  private NormalizedUtility() {}

  public record Candidate(
      String action,
      String target,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double energyCost,
      double risk,
      double distance,
      double handling,
      double switching,
      boolean allowed,
      String gate,
      UtilityEngine.Profile profile,
      String category,
      boolean ambient,
      boolean hardInterrupt,
      String circadianPhase,
      String circadianAffinity,
      double circadianMultiplier) {
    public Candidate(
        String action,
        String target,
        Genome17.Primary need,
        double benefit,
        double urgency,
        double energyCost,
        double risk,
        double distance,
        double handling,
        double switching,
        boolean allowed,
        String gate,
        UtilityEngine.Profile profile,
        String category,
        boolean ambient,
        boolean hardInterrupt) {
      this(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          category,
          ambient,
          hardInterrupt,
          "",
          "NONE",
          1);
    }

    public Candidate(
        String a,
        String t,
        Genome17.Primary n,
        double b,
        double u,
        double e,
        double r,
        double d,
        double h,
        double s,
        boolean ok,
        String gate) {
      this(a, t, n, b, u, e, r, d, h, s, ok, gate, profileFor(a, n), "BIOLOGICAL", false, false);
    }

    public Candidate {
      Objects.requireNonNull(action);
      target = target == null ? "" : target;
      Objects.requireNonNull(need);
      benefit = unit(benefit);
      urgency = unit(urgency);
      energyCost = unit(energyCost);
      risk = unit(risk);
      distance = unit(distance);
      handling = unit(handling);
      switching = unit(switching);
      gate = gate == null ? "" : gate;
    }

    public Candidate information(double value) {
      return new Candidate(
          action,
          target,
          need,
          .95,
          Math.min(.95, value),
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          "INFORMATION_GATHERING",
          false,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate urgency(double value) {
      return new Candidate(action, target, need, benefit, value, energyCost, risk, distance,
          handling, switching, allowed, gate, profile, category, ambient, hardInterrupt,
          circadianPhase, circadianAffinity, circadianMultiplier);
    }

    /** A provider-validated first step toward already-perceived food, not paid intake.
     * Physical availability still belongs to allowed/preflight; this conveys the goal. */
    public Candidate nutritionAccess(boolean knownMeal) {
      if (!knownMeal) return this;
      return new Candidate(action, target, Genome17.Primary.RESOURCE, benefit, urgency,
          energyCost, risk, distance, handling, switching, allowed, gate, profile,
          "NUTRITION_ACCESS", ambient, hardInterrupt,
          circadianPhase, circadianAffinity, circadianMultiplier);
    }

    public Candidate risk(double value) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          value,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          category,
          ambient,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate survivalTransit() {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          Math.max(.95, urgency),
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          "SURVIVAL_TRANSIT",
          false,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate gate(boolean ok, String reason) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          switching,
          ok,
          reason,
          profile,
          category,
          ambient,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate target(String value, double actualDistance, double cost) {
      return new Candidate(
          action,
          value,
          need,
          benefit,
          urgency,
          cost,
          risk,
          actualDistance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          category,
          ambient,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate ambient(boolean value) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          value ? "AMBIENT" : category,
          value,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate switching(double value) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          value,
          allowed,
          gate,
          profile,
          category,
          ambient,
          hardInterrupt,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate interrupt(boolean value) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          category,
          ambient,
          value,
          circadianPhase,
          circadianAffinity,
          circadianMultiplier);
    }

    public Candidate circadian(String phase, String affinity, double multiplier) {
      return new Candidate(
          action,
          target,
          need,
          benefit,
          urgency,
          energyCost,
          risk,
          distance,
          handling,
          switching,
          allowed,
          gate,
          profile,
          category,
          ambient,
          hardInterrupt,
          phase,
          affinity,
          Math.max(.65, Math.min(1.4, multiplier)));
    }
  }

  public record ScoreDetails(double biological, double psychological, double jitter) {}

  public record Evaluation(
      Candidate candidate,
      double score,
      double threshold,
      boolean eligible,
      String rejection,
      double expectedBenefit,
      double perceivedCost,
      double perceivedRisk,
      double startThreshold,
      double abortThreshold,
      DecisionTrace diagnostics, ScoreDetails scores) {
    public JsonObject trace() { return diagnostics.json(); }

    public Evaluation(Candidate c, double s, double t, boolean e, String r,
        double b, double cost, double risk, double start, double abort, JsonObject trace) {
      this(c, s, t, e, r, b, cost, risk, start, abort, new DecisionTrace(trace),
          new ScoreDetails(s, 0, 0));
    }

    public Evaluation(
        Candidate c,
        double s,
        double t,
        boolean e,
        String r,
        double b,
        double cost,
        double risk,
        double start,
        double abort) {
      this(c, s, t, e, r, b, cost, risk, start, abort, new DecisionTrace(JsonObject::new), new ScoreDetails(s, 0, 0));
    }

    public Evaluation(Candidate c, double s, double t, boolean e, String r) {
      this(
          c,
          s,
          t,
          e,
          r,
          c.benefit() * c.urgency(),
          c.energyCost(),
          c.risk(),
          t,
          t,
          new DecisionTrace(JsonObject::new), new ScoreDetails(s, 0, 0));
    }
  }

  public record Decision(Evaluation chosen, List<Evaluation> evaluations, InstinctSignals.Signal emergency) {
    public Decision(Evaluation chosen, List<Evaluation> evaluations) { this(chosen, evaluations, null); }
    /** Publish the accepted fallback without losing the original physiological context. */
    public Decision withChosen(Evaluation accepted) {
      return accepted == chosen ? this : new Decision(accepted, evaluations, emergency);
    }
    public JsonArray debug() {
      var out = new JsonArray();
      for (var e : evaluations) {
        var j = e.trace().deepCopy();
        j.addProperty("selected", e == chosen);
        j.addProperty("rejection", e.rejection());
        out.add(j);
      }
      return out;
    }
  }

  public static double unit(double n) {
    return UtilityEngine.unit(n);
  }

  private static UtilityEngine.Profile profileFor(String action, Genome17.Primary need) {
    if (need == Genome17.Primary.REPRODUCTION) return UtilityEngine.Profile.REPRODUCTION;
    if (need == Genome17.Primary.SAFETY) return UtilityEngine.Profile.SAFETY;
    if (need == Genome17.Primary.RESOURCE) return UtilityEngine.Profile.FORAGING;
    if (need == Genome17.Primary.ENVIRONMENT) return UtilityEngine.Profile.LOCOMOTION;
    return UtilityEngine.Profile.GENERAL;
  }

  private static boolean tolerated(Candidate c, GeneticProfile g) {
    return switch (g.tolerated()) {
      case RESOURCE_DEPRIVATION -> c.need() == Genome17.Primary.RESOURCE;
      case LOW_ENERGY -> c.need() == Genome17.Primary.ENERGY;
      case LOW_CONDITION -> c.need() == Genome17.Primary.CONDITION;
      case THREAT_STRESS -> c.need() == Genome17.Primary.SAFETY;
      case POOR_ENVIRONMENT -> c.need() == Genome17.Primary.ENVIRONMENT;
    };
  }

  private static boolean crisisMatch(Candidate c, GeneticProfile g, boolean same) {
    return switch (g.crisis()) {
      case ACQUIRE_RESOURCE -> c.need() == Genome17.Primary.RESOURCE;
      case REST_RECOVER ->
          c.need() == Genome17.Primary.ENERGY || c.need() == Genome17.Primary.CONDITION;
      case SEEK_SAFETY -> c.need() == Genome17.Primary.SAFETY;
      case IMPROVE_ENVIRONMENT -> c.need() == Genome17.Primary.ENVIRONMENT;
      case REPRODUCE -> c.need() == Genome17.Primary.REPRODUCTION;
      case CONTINUE_COMMITTED_ACTION -> same;
    };
  }

  private static double expectedBenefit(
      Candidate c, GeneticProfile g, boolean same, boolean crisis) {
    double exponent = 1.20 - .40 * unit((g.drive() - .8) / .4);
    double drive = Math.pow(c.urgency(), exponent);
    double deprivation = tolerated(c, g) ? Math.pow(drive, 1.35) : drive;
    return unit(
        c.benefit()
            * c.circadianMultiplier()
            * deprivation
            * (c.need() == g.primary() ? 1.18 : 1)
            * (crisis && crisisMatch(c, g, same) ? 1.15 : 1));
  }

  /** Cheap ordering estimate; intentionally excludes psychology/crisis just like the old preview. */
  public static double preview(Candidate c, GeneticProfile g) {
    if (!c.allowed()) return 0;
    return UtilityEngine.score(
        new UtilityEngine.ActionProposal(
            c.action(),
            TargetKey.parse(c.target()),
            c.category(),
            expectedBenefit(c, g, false, false),
            unit(c.energyCost() * g.costSensitivity()),
            unit(c.risk() * (1.25 - .50 * g.riskTolerance())),
            c.distance(),
            c.handling(),
            c.switching(),
            c.profile(),
            true,
            c.gate(),
            c.hardInterrupt()));
  }

  public static Evaluation evaluate(Candidate c, GeneticProfile g, boolean committed) {
    return evaluate(c, g, committed, false, null, 0, 0);
  }

  static Evaluation evaluate(
      Candidate c,
      GeneticProfile g,
      boolean same,
      boolean crisis,
      UUID id,
      long now,
      long commitAge) {
    double expected = expectedBenefit(c, g, same, crisis);
    double cost = unit(c.energyCost() * g.costSensitivity()),
        learnedRisk =
            id == null
                ? 0
                : com.taremon.anchorlib.biology.extension.BiologyExtensions.risk(
                    id, c.action(), c.target(), now),
        risk = unit((c.risk() + learnedRisk) * (1.25 - .50 * g.riskTolerance()));
    double exponent = 1.20 - .40 * unit((g.drive() - .8) / .4),
        drive = Math.pow(c.urgency(), exponent),
        deprivation = tolerated(c, g) ? Math.pow(drive, 1.35) : drive;
    boolean primary = c.need() == g.primary(), match = crisisMatch(c, g, same);
    var proposal =
        new UtilityEngine.ActionProposal(
            c.action(),
            TargetKey.parse(c.target()),
            c.category(),
            expected,
            cost,
            risk,
            c.distance(),
            c.handling(),
            c.switching(),
            c.profile(),
            c.allowed(),
            c.gate(),
            c.hardInterrupt());
    double base = UtilityEngine.score(proposal);
    double psych =
        id == null || !c.allowed()
            ? 0
            : com.taremon.anchorlib.biology.extension.BiologyExtensions.utility(
                id, c.action(), c.target(), now);
    double cap = c.ambient() ? .30 : .25;
    psych = Math.max(-cap, Math.min(cap, psych));
    // Habits bias a motivated action; they cannot supply the missing physiological need.
    if (psych > 0) psych = Math.min(psych, cap * c.urgency());
    if (!c.ambient() && c.urgency() < .05) psych = Math.min(0, psych);
    double jitter =
        c.ambient() && id != null
            ? UtilityEngine.ambientJitter(id, now, c.action(), proposal.target())
            : 0;
    double score = c.allowed() ? unit(base + psych + jitter) : 0,
        threshold = same ? g.abortThreshold() : g.startThreshold();
    boolean eligible = c.allowed() && (c.hardInterrupt() || score >= threshold);
    final double psychDelta = psych;
    var diagnostic = new DecisionTrace(() -> {
    var j = new JsonObject();
    j.addProperty("circadianPhase", c.circadianPhase());
    j.addProperty("circadianAffinity", c.circadianAffinity());
    j.addProperty("circadianMultiplier", c.circadianMultiplier());
    j.addProperty("preCircadianBenefit", c.benefit());
    j.addProperty("postCircadianBenefit", c.benefit() * c.circadianMultiplier());
    j.addProperty("action", c.action());
    j.addProperty("target", c.target());
    j.addProperty("category", c.category());
    j.addProperty("need", c.need().name());
    j.addProperty("allowed", c.allowed());
    j.addProperty("gate", c.gate());
    j.addProperty("rawBenefit", c.benefit());
    j.addProperty("benefit", c.benefit());
    j.addProperty("rawUrgency", c.urgency());
    j.addProperty("urgency", c.urgency());
    j.addProperty("driveAdjustedUrgency", drive);
    j.addProperty("deprivationAdjustedUrgency", deprivation);
    j.addProperty("primaryMatch", primary);
    j.addProperty("crisisMode", crisis);
    j.addProperty("crisisMatch", match);
    j.addProperty("expectedBenefit", expected);
    j.addProperty("expectedEnergyCost", c.energyCost());
    j.addProperty("energyCost", c.energyCost());
    j.addProperty("costSensitivity", g.costSensitivity());
    j.addProperty("perceivedEnergyCost", cost);
    j.addProperty("perceivedCost", cost);
    j.addProperty("learnedRisk", learnedRisk);
    j.addProperty("objectiveRisk", c.risk());
    j.addProperty("risk", c.risk());
    j.addProperty("riskTolerance", g.riskTolerance());
    j.addProperty("perceivedRisk", risk);
    j.addProperty("distance", c.distance());
    j.addProperty("handling", c.handling());
    j.addProperty("switching", c.switching());
    j.addProperty("utilityProfile", c.profile().name());
    j.addProperty("baseBiologicalScore", base);
    j.addProperty("psychDelta", psychDelta);
    j.addProperty("ambientJitter", jitter);
    j.addProperty("finalScore", score);
    j.addProperty("score", score);
    j.addProperty("threshold", threshold);
    j.addProperty("startThreshold", g.startThreshold());
    j.addProperty("abortThreshold", g.abortThreshold());
    j.addProperty("incumbent", same);
    j.addProperty("commitAge", commitAge);
    j.addProperty("minimumCommitTicks", g.minimumCommitTicks());
    j.addProperty("switchMargin", g.switchMargin());
    j.addProperty("targetSwitchMargin", g.targetSwitchMargin());
    j.addProperty("hardInterrupt", c.hardInterrupt());
    j.addProperty("thresholdBypassed", eligible && c.hardInterrupt() && score < threshold);
    j.addProperty("eligible", eligible);
    j.addProperty("preflight", "PENDING");
      return j;
    });
    return new Evaluation(
        c,
        score,
        threshold,
        eligible,
        !c.allowed() ? c.gate() : eligible ? "" : "below threshold",
        expected,
        cost,
        risk,
        g.startThreshold(),
        g.abortThreshold(),
        diagnostic, new ScoreDetails(base, psychDelta, jitter));
  }

  public static Decision choose(
      List<Candidate> cs, GeneticProfile g, String action, String target) {
    return choose(cs, g, action, target, null, 0);
  }

  public static Decision choose(
      List<Candidate> cs, GeneticProfile g, String action, String target, UUID id, long now) {
    return decide(
        cs,
        g,
        new UtilityEngine.Commitment(
            action, TargetKey.parse(target), now - g.minimumCommitTicks(), 0),
        id,
        now,
        null);
  }

  public static Decision decide(
      List<Candidate> cs,
      GeneticProfile g,
      UtilityEngine.Commitment current,
      UUID id,
      long now,
      com.taremon.anchorlib.ai.FailedTargetMemory failures) {
    return decide(cs, g, current, id, now, failures, false);
  }

  public static Decision decide(
      List<Candidate> cs,
      GeneticProfile g,
      UtilityEngine.Commitment current,
      UUID id,
      long now,
      com.taremon.anchorlib.ai.FailedTargetMemory failures,
      boolean orderedGoals) {
    return decide(cs, g, current, id, now, failures, orderedGoals, null, null);
  }

  public static Decision decide(
      List<Candidate> cs,
      GeneticProfile g,
      UtilityEngine.Commitment current,
      UUID id,
      long now,
      com.taremon.anchorlib.ai.FailedTargetMemory failures,
      boolean orderedGoals,
      AdaptiveExperience adaptation,
      BiologicalSnapshot snapshot) {
    long severe =
        cs.stream()
            .filter(Candidate::allowed)
            .filter(c -> c.urgency() >= .80 && !c.ambient())
            .map(Candidate::need)
            .distinct()
            .count();
    boolean crisis = severe >= 2;
    var evaluated = new ArrayList<Evaluation>();
    var scored = new ArrayList<UtilityEngine.Scored>();
    for (var original : cs) {
      var c =
          failures != null && failures.blocked(TargetKey.parse(original.target()), now)
              ? original.gate(false, "target failure cooldown")
              : original;
      boolean same =
          current.action().equals(c.action())
              && current.target().equals(TargetKey.parse(c.target()));
      if (!current.action().isEmpty() && !same) c = c.switching(Math.max(c.switching(), 1));
      var e =
          evaluate(c, g, same, crisis, id, now, same ? Math.max(0, now - current.started()) : 0);
      if (adaptation != null && snapshot != null && c.allowed()) {
        double learned =
            c.hardInterrupt()
                ? 0
                : adaptation.modifier(
                    c.action(), TargetKey.parse(c.target()), snapshot, c.urgency());
        double adaptedScore = unit(e.score() + learned);
        e.diagnostics().addProperty("adaptiveDelta", learned);
        e.diagnostics().addProperty("adaptiveContext", AdaptiveExperience.context(snapshot));
        e.diagnostics().addProperty("score", adaptedScore);
        e.diagnostics().addProperty("finalScore", adaptedScore);
        boolean eligible = c.hardInterrupt() || adaptedScore >= e.threshold();
        e.diagnostics().addProperty("eligible", eligible);
        e =
            new Evaluation(
                c,
                adaptedScore,
                e.threshold(),
                eligible,
                eligible ? "" : "below threshold",
                e.expectedBenefit(),
                e.perceivedCost(),
                e.perceivedRisk(),
                e.startThreshold(),
                e.abortThreshold(),
                e.diagnostics(), e.scores());
      }
      evaluated.add(e);
      var p =
          new UtilityEngine.ActionProposal(
              c.action(),
              TargetKey.parse(c.target()),
              c.category(),
              e.expectedBenefit(),
              e.perceivedCost(),
              e.perceivedRisk(),
              c.distance(),
              c.handling(),
              c.switching(),
              c.profile(),
              c.allowed(),
              c.gate(),
              c.hardInterrupt());
      scored.add(
          new UtilityEngine.Scored(
              p,
              e.scores().biological(),
              e.scores().psychological(),
              e.scores().jitter(),
              e.score(),
              e.eligible(),
              e.rejection()));
    }
    var selectionPool = scored;
    // Only a real survival interrupt has absolute priority. Reproduction must compete
    // with feeding/recovery; a lexical action tier must not erase physiological trade-offs.
    for (var e : evaluated)
      e.diagnostics().addProperty("lifeGoalPriority", GoalPriority.rank(e.candidate()));
    if (evaluated.stream()
        .anyMatch(e -> e.eligible() && e.candidate().category().equals("SURVIVAL_TRANSIT"))) {
      selectionPool = new ArrayList<>();
      for (int i = 0; i < scored.size(); i++) {
        var c = evaluated.get(i).candidate();
        if (c.hardInterrupt() || c.category().equals("SURVIVAL_TRANSIT"))
          selectionPool.add(scored.get(i));
      }
    }

    // A known meal becomes a survival priority under severe hunger; ordinary
    // reproduction/habitat/feeding still compete continuously below that physiological crisis.
    boolean urgentNutrition =
        evaluated.stream()
            .anyMatch(e -> e.eligible() && (e.candidate().category().equals("IMMEDIATE_NUTRITION") || e.candidate().category().equals("IMMEDIATE_HYDRATION")));
    boolean survivalTransit =
        evaluated.stream()
            .anyMatch(e -> e.eligible() && e.candidate().category().equals("SURVIVAL_TRANSIT"));
    if (urgentNutrition && !survivalTransit) {
      selectionPool = new ArrayList<>();
      for (int i = 0; i < scored.size(); i++) {
        var c = evaluated.get(i).candidate();
        if (c.hardInterrupt() || c.category().equals("IMMEDIATE_NUTRITION") || c.category().equals("IMMEDIATE_HYDRATION"))
          selectionPool.add(scored.get(i));
      }
    }
    var choice =
        UtilityEngine.select(
            selectionPool,
            current,
            new UtilityEngine.Policy(
                g.startThreshold(),
                g.abortThreshold(),
                g.minimumCommitTicks(),
                g.switchMargin(),
                g.targetSwitchMargin()),
            now);
    Evaluation chosen = null;
    for (int i = 0; i < scored.size(); i++)
      if (scored.get(i) == choice.chosen()) {
        chosen = evaluated.get(i);
        chosen.diagnostics().addProperty("selectionReason", choice.reason());
        break;
      }
    return new Decision(chosen, List.copyOf(evaluated));
  }
}
