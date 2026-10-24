package com.taremon.anchorlib.biology.genetics;

import com.taremon.anchorlib.biology.genetics.Genome17;
import static com.taremon.anchorlib.biology.genetics.Genome17.Locus.*;

/** Derived once when a genome is installed, never recomputed by a sensor/frame. */
public record GeneticProfile(
    double drive,
    double costSensitivity,
    double startThreshold,
    double abortThreshold,
    double riskTolerance,
    double metabolism,
    double resilience,
    double recovery,
    double oxygenTolerance,
    double plasticity,
    double fertility,
    double maturation,
    double longevity,
    Genome17.Primary primary,
    Genome17.Tolerance tolerated,
    Genome17.Crisis crisis,
    double persistence) {
  private static double unit(Genome17 g, Genome17.Locus l) {
    return (g.value(l) - 1) / 8.0;
  }

  private static double bounded(Genome17 g, Genome17.Locus l) {
    return .8 + .4 * unit(g, l);
  }

  public static GeneticProfile of(Genome17 g) {
    double threshold = .12 + .28 * unit(g, ACTION_THRESHOLD);
    return new GeneticProfile(
        bounded(g, DRIVE_INTENSITY),
        .6 + .8 * unit(g, ACTION_COST_SENSITIVITY),
        threshold,
        threshold * (.80 - .55 * unit(g, PERSISTENCE)),
        unit(g, RISK_TOLERANCE),
        bounded(g, METABOLIC_EFFICIENCY),
        bounded(g, DEPRIVATION_RESILIENCE),
        bounded(g, RECOVERY_EFFICIENCY),
        .85 + .30 * unit(g, OXYGEN_TOLERANCE),
        bounded(g, HABITAT_PLASTICITY),
        bounded(g, FERTILITY),
        bounded(g, MATURATION_RATE),
        bounded(g, LONGEVITY),
        Genome17.Primary.values()[g.value(PRIMARY_VALUE)],
        Genome17.Tolerance.values()[g.value(DEPRIVATION_TOLERANCE)],
        Genome17.Crisis.values()[g.value(CRISIS_PRIORITY)],
        unit(g, PERSISTENCE));
  }

  public long minimumCommitTicks() {
    return Math.round(12 + 48 * persistence);
  }

  public double switchMargin() {
    return .03 + .09 * persistence;
  }

  public double targetSwitchMargin() {
    return .02 + .05 * persistence;
  }
}
