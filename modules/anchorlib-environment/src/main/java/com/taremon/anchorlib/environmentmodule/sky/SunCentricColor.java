package com.taremon.anchorlib.environmentmodule.sky;

/** Warm cap points at the actual world sun, not a fixed horizon direction. */
public final class SunCentricColor {
  public static double[] angular(double degrees) {
    double[][] stop = {
      {0, 1, .95, .76},
      {12, 1, .80, .42},
      {35, .95, .34, .24},
      {60, .60, .25, .62},
      {100, .12, .20, .38},
      {180, .08, .16, .32}
    };
    degrees = Math.max(0, Math.min(180, degrees));
    for (int i = 1; i < stop.length; i++)
      if (degrees <= stop[i][0]) {
        var a = stop[i - 1];
        var b = stop[i];
        double f = (degrees - a[0]) / (b[0] - a[0]);
        return new double[] {
          a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, a[3] + (b[3] - a[3]) * f
        };
      }
    return new double[] {.08, .16, .32};
  }

  private SunCentricColor() {}
}
