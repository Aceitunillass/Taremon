package com.taremon.anchorlib.environment;

/** Finite radial contribution; consumers choose the radius, intensity and aggregation. */
public final class ScalarInfluence {
  private ScalarInfluence() {}

  public static double contribution(double strength, double distance, double reach) {
    if (!Double.isFinite(strength)
        || !Double.isFinite(distance)
        || !Double.isFinite(reach)
        || distance < 0
        || reach <= 0) throw new IllegalArgumentException();
    return Math.max(0, Math.min(1, strength)) * Math.max(0, 1 - distance / reach);
  }
}
