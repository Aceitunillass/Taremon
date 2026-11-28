package com.taremon.anchorlib.ai;

import java.util.*;

/** Generic normalized ranking. No biological considerations or inherited traits. */
public final class UtilityEngine {
  private UtilityEngine() {}

  public enum Profile {
    GENERAL(.30, .30, .18, .14, .08),
    FORAGING(.28, .24, .24, .16, .08),
    LOCOMOTION(.34, .18, .28, .12, .08),
    REPRODUCTION(.24, .30, .16, .22, .08),
    SAFETY(.18, .46, .18, .10, .08);
    final double energy, risk, distance, handling, switching;

    Profile(double e, double r, double d, double h, double s) {
      energy = e;
      risk = r;
      distance = d;
      handling = h;
      switching = s;
    }
  }

  public record ActionProposal(
      String action,
      TargetKey target,
      String category,
      double expectedBenefit,
      double perceivedCost,
      double perceivedRisk,
      double distance,
      double handling,
      double switching,
      Profile profile,
      boolean allowed,
      String gate,
      boolean hardInterrupt) {
    public ActionProposal {
      Objects.requireNonNull(action);
      Objects.requireNonNull(target);
      Objects.requireNonNull(profile);
      expectedBenefit = unit(expectedBenefit);
      perceivedCost = unit(perceivedCost);
      perceivedRisk = unit(perceivedRisk);
      distance = unit(distance);
      handling = unit(handling);
      switching = unit(switching);
      gate = gate == null ? "" : gate;
    }
  }

  public record Scored(
      ActionProposal proposal,
      double baseScore,
      double modifier,
      double jitter,
      double score,
      boolean eligible,
      String rejection) {}

  public record Policy(
      double startThreshold,
      double abortThreshold,
      long minimumCommitTicks,
      double switchMargin,
      double targetSwitchMargin) {}

  public record Commitment(String action, TargetKey target, long started, long id) {
    public static Commitment empty() {
      return new Commitment("", new TargetKey.NoTarget(), 0, 0);
    }

    public boolean matches(ActionProposal p) {
      return action.equals(p.action()) && target.equals(p.target());
    }
  }

  public record Selection(Scored chosen, List<Scored> ranked, String reason) {}

  public static double unit(double v) {
    return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
  }

  public static double smoothstep(double a, double b, double x) {
    if (!Double.isFinite(x)) return 0;
    if (x <= a) return 0;
    if (x >= b) return 1;
    double t = (x - a) / (b - a);
    return t * t * (3 - 2 * t);
  }

  public static double score(ActionProposal p) {
    var w = p.profile();
    double penalty =
        w.energy * p.perceivedCost()
            + w.risk * p.perceivedRisk()
            + w.distance * p.distance()
            + w.handling * p.handling()
            + w.switching * p.switching();
    return p.allowed() ? unit(p.expectedBenefit() * (1 - penalty)) : 0;
  }

  public static Selection select(
      List<Scored> source, Commitment incumbent, Policy policy, long now) {
    var ranked =
        source.stream().sorted(Comparator.comparingDouble(Scored::score).reversed()).toList();
    Scored best = null, current = null, interrupt = null;
    for (var e : ranked) {
      if (!e.proposal().allowed() || !e.eligible() || !Double.isFinite(e.score())) continue;
      // Ranking is descending: retain the first (strongest) feasible incumbent proposal.
      if (current == null && incumbent.matches(e.proposal()) && e.score() >= policy.abortThreshold()) current = e;
      if (e.proposal().hardInterrupt()) {
        if (interrupt == null) interrupt = e;
      }
      if (best == null && e.score() >= policy.startThreshold()) best = e;
    }
    if (interrupt != null) return new Selection(interrupt, ranked, "hard interrupt");
    if (current == null)
      return new Selection(best, ranked, "incumbent invalid or below abort threshold");
    if (now >= incumbent.started() && now - incumbent.started() < policy.minimumCommitTicks())
      return new Selection(current, ranked, "minimum commitment");
    if (best == null)
      return new Selection(current, ranked, "incumbent remains above abort threshold");
    double margin =
        current.proposal().action().equals(best.proposal().action())
            ? policy.targetSwitchMargin()
            : policy.switchMargin();
    return best.score() >= current.score() + margin
        ? new Selection(best, ranked, "challenger exceeds margin")
        : new Selection(current, ranked, "hysteresis holds incumbent");
  }

  public static double ambientJitter(UUID id, long now, String action, TargetKey target) {
    long seed =
        id.getMostSignificantBits()
            ^ id.getLeastSignificantBits()
            ^ (now / 200) * 0x9e3779b97f4a7c15L
            ^ action.hashCode()
            ^ target.hashCode();
    // Exactly java.util.Random's first nextDouble, without allocating an RNG per proposal.
    long state = (seed ^ 0x5DEECE66DL) & ((1L << 48) - 1);
    state = (state * 0x5DEECE66DL + 0xBL) & ((1L << 48) - 1);
    long high = state >>> 22;
    state = (state * 0x5DEECE66DL + 0xBL) & ((1L << 48) - 1);
    return ((high << 27) + (state >>> 21)) * 0x1.0p-53 * .03 - .015;
  }
}
