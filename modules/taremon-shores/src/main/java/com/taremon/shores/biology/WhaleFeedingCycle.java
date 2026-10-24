package com.taremon.shores.biology;

/** Shared server/render aperture of the finite 80-unit feeding cycle. */
public final class WhaleFeedingCycle {
  public static double aperture(double phase) {
    if (phase < 0) return 0;
    return smooth((phase - 3) / 12) * (1 - smooth((phase - 58) / 20));
  }

  private static double smooth(double x) {
    x = Math.max(0, Math.min(1, x));
    return x * x * (3 - 2 * x);
  }

  private WhaleFeedingCycle() {}
}
