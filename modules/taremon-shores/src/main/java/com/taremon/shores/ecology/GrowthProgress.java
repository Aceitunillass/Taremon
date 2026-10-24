package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Growth uses paid active time, accumulated across nutrition windows. */
public final class GrowthProgress {
  private GrowthProgress() {}

  public static double credit(double previous, int ticks, double ratio) {
    return Math.max(0, previous) + Math.max(0, ticks) * Math.max(0, Math.min(1, ratio));
  }

  public static boolean ready(double credit, int interval) {
    return credit + 1e-9 >= interval;
  }
}
