package com.taremon.anchorlib.environmentmodule.client;

/** Vanilla fluid tint/alpha and max light from the water block and the block above it. */
public final class WaterVisualMaterial {
  private WaterVisualMaterial() {}

  public static float red(int argb) {
    return (argb >>> 16 & 255) / 255f;
  }

  public static float green(int argb) {
    return (argb >>> 8 & 255) / 255f;
  }

  public static float blue(int argb) {
    return (argb & 255) / 255f;
  }

  public static float alpha(int argb) {
    return (argb >>> 24 & 255) / 255f;
  }

  public static int light(int water, int above) {
    return Math.max(water & 255, above & 255)
        | (Math.max(water >>> 16 & 255, above >>> 16 & 255) << 16);
  }
}
