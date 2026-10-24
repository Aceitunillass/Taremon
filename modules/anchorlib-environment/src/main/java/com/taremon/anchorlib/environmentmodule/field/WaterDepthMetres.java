package com.taremon.anchorlib.environmentmodule.field;

/** Physical length, deliberately separate from the normalized 0..1 ScalarValue. */
public record WaterDepthMetres(boolean available, double value) {
  public static final WaterDepthMetres UNAVAILABLE = new WaterDepthMetres(false, Double.NaN);

  public WaterDepthMetres {
    if (available && (!Double.isFinite(value) || value < 0))
      throw new IllegalArgumentException("Invalid water depth");
    if (!available) value = Double.NaN;
  }

  public static WaterDepthMetres available(double metres) {
    return new WaterDepthMetres(true, metres);
  }
}
