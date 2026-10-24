package com.taremon.anchorlib.environmentmodule.sky;

/** Visual-only square paths and deterministic, gradual exchanges of orbital host. */
public final class SquareOrbit {
  public record Point(double x, double z) {}

  public static Point point(double phase, double radius) {
    double t = (phase - Math.floor(phase)) * 4;
    int side = (int) t;
    double u = t - side;
    return switch (side) {
      case 0 -> new Point(radius, radius * (2 * u - 1));
      case 1 -> new Point(radius * (1 - 2 * u), radius);
      case 2 -> new Point(-radius, radius * (1 - 2 * u));
      default -> new Point(radius * (2 * u - 1), -radius);
    };
  }

  private static boolean moon(long seed, int satellite, long epoch) {
    return (LocalLightning.mix(seed ^ ((satellite + 1L) * 0x9E3779B97F4A7C15L) ^ epoch) & 3) != 0;
  }

  public static double moonWeight(long seed, int satellite, double clock) {
    long epoch = (long) Math.floor(clock / 5600);
    double t = Math.max(0, Math.min(1, (clock - epoch * 5600) / 240));
    t = t * t * (3 - 2 * t);
    double before = moon(seed, satellite, epoch - 1) ? 1 : 0,
        after = moon(seed, satellite, epoch) ? 1 : 0;
    return before + (after - before) * t;
  }

  private SquareOrbit() {}
}
