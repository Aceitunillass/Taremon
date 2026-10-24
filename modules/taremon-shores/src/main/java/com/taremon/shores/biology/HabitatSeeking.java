package com.taremon.shores.biology;

/** Aspiration uses real local observations; a survey waypoint is not a promised improvement. */
public final class HabitatSeeking {
  /** Route preference uses every measured factor; the limiting suitability remains unchanged.
   * A food bottleneck must not make hot/cold/deep cells indistinguishable. Unknown cells
   * retain an exploratory prior and never acquire invented scalar measurements. */
  public static double navigation(
      double score, String gate, java.util.Map<String, Double> factors) {
    if (!gate.isEmpty()) return 0;
    if (factors.isEmpty()) return gate.isEmpty() ? Math.max(0, Math.min(1, score)) : 0;
    double sum = 0, min = 1;
    int n = 0;
    for (var e : factors.entrySet()) {
      if (("food".equals(e.getKey()) || "structuralMinerals".equals(e.getKey()))) continue;
      double v = com.taremon.anchorlib.biology.suitability.SuitabilityEngine.unit(e.getValue());
      sum += v;
      min = Math.min(min, v);
      n++;
    }
    if (n == 0) return Math.max(0, Math.min(1, score));
    return .35 * min + .50 * sum / n + .15 * Math.max(0, Math.min(1, score));
  }

  public static double navigation(com.taremon.shores.ecology.HabitatProfiles.Result h) {
    return navigation(h.score(), h.hardGate(), h.factors());
  }

  public static double navigation(
      com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Result h) {
    return navigation(h.score(), h.hardGate(), h.factors());
  }

  private HabitatSeeking() {}

  public static boolean better(double current, double observed) {
    return Double.isFinite(current)
        && Double.isFinite(observed)
        && current >= 0
        && observed <= 1
        && observed - current >= .01 - 1e-9;
  }

  public static double target(double current) {
    return Math.min(1, Math.max(0, current) + .01);
  }

  public static boolean affordable(double energy) {
    return energy > .2;
  }

  /** Include near probes even after failures; juveniles must exceed the 0.9-block arrival radius. */
  public static double probeDistance(int index, boolean baby, int failures) {
    if (baby) return index % 4 == 3 ? Math.min(6, 2.5 + failures) : index % 2 == 0 ? 1.25 : 1.75;
    return switch (Math.floorMod(index, 4)) {
      case 0 -> 1.5;
      case 1 -> Math.min(14, 6 + failures * 1.5);
      case 2 -> 2.5;
      default -> 4;
    };
  }
}
