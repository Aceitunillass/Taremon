package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

public final class ShorePreyValue {
  private ShorePreyValue() {}

  public record Value(double benefit, double handling, double risk) {}

  public static Value murex(double mass, double shellRemaining, boolean partialDrill, double risk) {
    double access =
        shellRemaining <= 0 ? 1 : shellRemaining <= .25 ? .95 : shellRemaining <= .6 ? .82 : .65;
    double handling =
        shellRemaining <= 0 ? .08 : shellRemaining <= .25 ? .18 : shellRemaining <= .6 ? .32 : .48;
    return new Value(
        com.taremon.anchorlib.ai.UtilityEngine.unit(
            .75 * Math.min(1, mass / .35) + .25 * access + (partialDrill ? .08 : 0)),
        handling,
        risk);
  }

  public static Value gull(double mass, boolean carcass, double remaining, double risk) {
    return new Value(
        com.taremon.anchorlib.ai.UtilityEngine.unit(mass / .35 * (remaining > 0 ? .65 : 1)),
        carcass ? .05 : remaining > 0 ? .55 : .1,
        carcass ? .01 : risk);
  }
}
