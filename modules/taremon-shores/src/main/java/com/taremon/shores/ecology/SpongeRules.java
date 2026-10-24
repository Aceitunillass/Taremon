package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Pure lifecycle rules shared by spawning, erosion and offline checks. */
public final class SpongeRules {
  public static final int GROWTH_STAGES = 12;
  public static final int COLONIZATION_DELAY = 600, GROWTH_INTERVAL = 200, LIFETIME = 24000;

  public static double boneBudget(double dt) {
    return Math.min(.002, Math.max(0, dt) * .000005);
  }

  private SpongeRules() {}

  public static boolean eligible(
      boolean occupied, boolean colonized, int step, int total, boolean hermitTarget) {
    return total > 0 && step > 0 && !occupied && !colonized && !hermitTarget;
  }

  public static int shellRemaining(int original, int stage) {
    return Math.max(
        0,
        (int)
            ((long) original
                * (GROWTH_STAGES - Math.min(GROWTH_STAGES, Math.max(0, stage)))
                / GROWTH_STAGES));
  }
}
