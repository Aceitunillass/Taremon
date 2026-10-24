package com.taremon.anchorlib.environmentmodule.field;

/** Captured once per bounded sweep; no per-cell clock/weather allocations. */
public record FlowClimate(
    double fade,
    double windX,
    double windZ,
    double tideVelocity,
    double radiation,
    double bias,
    double cooling) {
  public static double windDrag(double depth) {
    return .06 * Math.max(0, Math.min(1, 1 - depth / 8));
  }

  public static double windStrength(double cloud, double rain) {
    return rain > .8 && cloud > .85
        ? .55 + .30 * rain
        : rain > .01 ? .30 + .30 * rain : cloud > .5 ? .20 + .25 * cloud : .10 + .20 * cloud;
  }

  public static final FlowClimate NONE = new FlowClimate(0, 0, 0, 0, 0, 0, 0);
}
