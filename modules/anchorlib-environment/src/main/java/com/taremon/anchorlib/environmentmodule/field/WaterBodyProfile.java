package com.taremon.anchorlib.environmentmodule.field;

/** Shores water-body interpretation. Derived cache, never an additional light scalar. */
public record WaterBodyProfile(double surfaceY, double meanDepth, double exposure, double mixing) {
  public static final WaterBodyProfile UNKNOWN = new WaterBodyProfile(Double.NaN, 1, 0, 0);

  public boolean available() {
    return Double.isFinite(surfaceY);
  }
}
