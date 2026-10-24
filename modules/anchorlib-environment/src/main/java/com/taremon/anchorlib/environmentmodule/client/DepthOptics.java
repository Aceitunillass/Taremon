package com.taremon.anchorlib.environmentmodule.client;

/** Precomputed visual response in 1/16-block increments. Runtime work is a table lookup and interpolation. */
public final class DepthOptics {
  private static final int STEPS = 1536;
  private static final float[] DARK = new float[STEPS + 1], FAR = new float[STEPS + 1];

  static {
    for (int i = 0; i <= STEPS; i++) {
      double d = i / 16.;
      DARK[i] = (float) (1 - Math.exp(-Math.pow(d / 18., 1.7)));
      FAR[i] = (float) (1.25 + 94.75 * Math.exp(-Math.pow(d / 13., 1.8)));
    }
  }

  public static void warmup() {}

  public static float darkness(double depth, double exposure) {
    if (!Double.isFinite(depth) || !Double.isFinite(exposure)) return 0;
    return (float) (1 - (1 - sample(DARK, depth)) * Math.max(.03, Math.min(1, exposure)));
  }

  public static float far(double depth) {
    return sample(FAR, depth);
  }

  private static float sample(float[] table, double depth) {
    if (!Double.isFinite(depth)) return table[0];
    double x = Math.max(0, Math.min(STEPS, depth * 16));
    int a = (int) x;
    return table[a] + (table[Math.min(STEPS, a + 1)] - table[a]) * (float) (x - a);
  }

  private DepthOptics() {}
}
