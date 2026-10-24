package com.taremon.anchorlib.environmentmodule.client;

/** Two Minecraft pixels per layer: all water faces remain axis aligned. */
public final class BlockyWaveGeometry {
  public static final double STEP = 2. / 16;

  private BlockyWaveGeometry() {}

  public static double layer(double height) {
    return Math.max(0, Math.round(height / STEP) * STEP);
  }

  public static double runup(double crest, int distance) {
    return layer(crest - distance * STEP);
  }

  public static boolean exposedWater(boolean water, boolean waterAbove) {
    return water && !waterAbove;
  }
}
