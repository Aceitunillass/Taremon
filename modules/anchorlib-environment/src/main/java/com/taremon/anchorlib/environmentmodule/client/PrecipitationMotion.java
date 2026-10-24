package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environmentmodule.sky.LocalLightning;

/** Stateless independent droplets/flakes; a cached terrain sample never becomes a visible column. */
public final class PrecipitationMotion {
  public record Particle(
      double x, double y, double z, double width, double height, float opacity) {}

  private static double unit(long n) {
    return (LocalLightning.mix(n) >>> 11) * 0x1.0p-53;
  }

  public static Particle at(
      double x,
      double z,
      double low,
      double top,
      boolean snow,
      double time,
      long id,
      double windX,
      double windZ) {
    long seed = id * 0x632be59bd9b4e019L;
    double speed = snow ? .028 + .012 * unit(seed + 1) : .25 + .10 * unit(seed + 1),
        span = Math.max(.1, top - low),
        phase = (unit(seed + 2) + time * speed / span) % 1;
    if (phase < 0) phase++;
    double y = top - phase * span,
        X = x + (unit(seed + 3) - .5) * 1.6 + windX * phase * .45,
        Z = z + (unit(seed + 4) - .5) * 1.6 + windZ * phase * .45;
    if (snow) {
      X += .18 * Math.sin(time * .035 + unit(seed + 5) * 6.283);
      Z += .18 * Math.cos(time * .029 + unit(seed + 6) * 6.283);
    }
    double width = snow ? .075 + .05 * unit(seed + 7) : .05 + .015 * unit(seed + 7),
        height = snow ? width : .32 + .25 * unit(seed + 8);
    float fade = (float) Math.max(0, Math.min(1, Math.min((top - y) / .5, (y - low) / .5)));
    return new Particle(X, y, Z, width, height, fade);
  }

  private PrecipitationMotion() {}
}
