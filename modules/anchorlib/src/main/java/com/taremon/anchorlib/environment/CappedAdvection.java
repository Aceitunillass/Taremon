package com.taremon.anchorlib.environment;

/** Convex upstream mixing cannot create extrema. Caller supplies the canonical face-neighbour. */
public final class CappedAdvection {
  public static double scalar(double value, double upstream, double fraction, double cap) {
    if (!Double.isFinite(value + upstream + fraction + cap)) return value;
    double f = Math.max(0, Math.min(1, fraction));
    return value + Math.max(-Math.abs(cap), Math.min(Math.abs(cap), (upstream - value) * f));
  }

  public static double outflow(
      double available, double flow, double factor, double dt, double maximumFraction) {
    return Math.max(0, available)
        * Math.max(
            0,
            Math.min(
                maximumFraction, Math.max(0, flow) * Math.max(0, factor) * Math.max(0, dt) / 80));
  }

  private CappedAdvection() {}
}
