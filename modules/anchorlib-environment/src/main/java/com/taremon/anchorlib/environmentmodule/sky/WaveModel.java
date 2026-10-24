package com.taremon.anchorlib.environmentmodule.sky;

/** Three coordinated deterministic wave trains. No wave entities or physics. */
public final class WaveModel {
  public static double height(long seed, double x, double z, double ticks, double amplitude) {
    double v = 0;
    for (int i = 0; i < 3; i++) {
      long h = LocalLightning.mix(seed + i * 197L);
      double angle = Math.floorMod(h, 628) / 100.,
          length = 5 + Math.floorMod(h >>> 12, 12),
          speed = .014 + Math.floorMod(h >>> 24, 12) / 1000.;
      v +=
          Math.sin(
                  (Math.cos(angle) * x + Math.sin(angle) * z) / length * Math.PI * 2
                      - ticks * speed
                      + i * 2.1)
              * (i == 0 ? .55 : i == 1 ? .30 : .15);
    }
    return Math.max(-1, Math.min(1, v * amplitude));
  }

  public static double amplitude(int weather, long day) {
    return switch (weather) {
      case 3 -> .50 + Math.floorMod(day, 31) / 100.;
      case 2 -> .30 + Math.floorMod(day, 26) / 100.;
      case 1 -> .15 + Math.floorMod(day, 21) / 100.;
      default -> .05 + Math.floorMod(day, 11) / 100.;
    };
  }

  private WaveModel() {}
}
