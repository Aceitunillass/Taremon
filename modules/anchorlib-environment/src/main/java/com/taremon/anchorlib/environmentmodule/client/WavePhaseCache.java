package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environmentmodule.sky.LocalLightning;

/** Fixed spatial phases. Keeps the original IEEE-754 expression order; simulation uses WaveModel unchanged. */
public final class WavePhaseCache {
  private final double[] cos = new double[3],
      sin = new double[3],
      length = new double[3],
      speed = new double[3];

  public WavePhaseCache(long seed) {
    for (int i = 0; i < 3; i++) {
      long h = LocalLightning.mix(seed + i * 197L);
      double angle = Math.floorMod(h, 628) / 100.;
      cos[i] = Math.cos(angle);
      sin[i] = Math.sin(angle);
      length[i] = 5 + Math.floorMod(h >>> 12, 12);
      speed[i] = .014 + Math.floorMod(h >>> 24, 12) / 1000.;
    }
  }

  public void phase(double x, double z, double[] output, int offset) {
    for (int i = 0; i < 3; i++)
      output[offset + i] = (cos[i] * x + sin[i] * z) / length[i] * Math.PI * 2;
  }

  public double height(double[] phases, int offset, double ticks, double amplitude) {
    double v = 0;
    for (int i = 0; i < 3; i++)
      v +=
          Math.sin(phases[offset + i] - ticks * speed[i] + i * 2.1)
              * (i == 0 ? .55 : i == 1 ? .30 : .15);
    return Math.max(-1, Math.min(1, v * amplitude));
  }
}
