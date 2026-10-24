package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Shell-only nutrition. Hunger and energy use the same 0..1000 scales as fauna. */
public final class SpongeMetabolism {
  private SpongeMetabolism() {}

  public static boolean eat(int hunger, int energy, boolean resting) {
    return hunger >= 100 && energy >= (resting ? 700 : 100);
  }

  public static int remaining(int original, int feedingTicks) {
    return Math.max(
        0, original - (int) ((long) original * Math.min(2200, Math.max(0, feedingTicks)) / 2200));
  }
}
