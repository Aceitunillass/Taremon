package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

public final class ExplorationRules {
  private ExplorationRules() {}

  public static boolean visible(double distanceSquared, boolean sight) {
    return distanceSquared <= 64 && sight;
  }

  public static double step(double delta) {
    return Math.max(-8, Math.min(8, delta));
  }

  public static double moistureRate(
      boolean retains, boolean sheltered, boolean nearby, double normal) {
    return retains && sheltered ? (nearby ? .04 : .15) : normal * (nearby ? .20 : 1);
  }
}
