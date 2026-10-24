package com.taremon.anchorlib.environmentmodule.sky;

/** Visual spill of a positive crest into loaded, unobstructed space. No fluid placement. */
public final class WaveEdgeMotion {
  private WaveEdgeMotion() {}

  public record Spill(double reach, double drop) {}

  public static Spill spill(double crest, double base, double amplitude, double clearance) {
    double rise = Math.max(0, crest - base),
        pulse = SolarClimate.unit(rise / Math.max(.025, amplitude));
    pulse = SolarClimate.smooth(pulse);
    if (clearance <= 0 || rise <= .005) return new Spill(0, 0);
    return new Spill(.70 * pulse, Math.min(3, clearance) * pulse);
  }

  public static double height(double start, double base, double drop, double fraction) {
    double f = SolarClimate.unit(fraction);
    return start + (base - drop - start) * f * f;
  }
}
