package com.taremon.anchorlib.environmentmodule.client;

/** Pixel-sized relaxation for a transient shore film, in simulation ticks. */
public final class WaveWashMotion {
  public static final double PIXEL = 2. / 16;

  private WaveWashMotion() {}

  /** Advancing crest followed by a longer draining backwash. Purely visual. */
  public static double swash(double ticks, double distance) {
    double phase = ((ticks / 160 - distance / 20) % 1 + 1) % 1;
    return phase < .25 ? phase / .25 : Math.pow((1 - phase) / .75, 2);
  }

  public static double shoreHeight(double tide, double amplitude, double ticks, int distance) {
    return pixel(
        Math.max(0, tide + Math.max(0, amplitude) * swash(ticks, 0) - (distance - 1) * PIXEL));
  }

  public static double relax(double current, double target, double ticks) {
    if (ticks <= 0) return current;
    double step = PIXEL * ticks / 2;
    return current < target ? Math.min(target, current + step) : Math.max(target, current - step);
  }

  public static double pixel(double h) {
    return Math.max(0, Math.floor(h / PIXEL + .000001) * PIXEL);
  }

  public static double reach(double crest) {
    return Math.min(16, Math.max(0, crest) / PIXEL);
  }
}
