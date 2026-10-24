package com.taremon.shores.audio;

import java.util.*;

/** Audio gains only. Does not write weather, currents, scalars or organism state. */
public final class AudioScene {
  public record Context(
      boolean underwater,
      boolean overworld,
      double depth,
      double water,
      double shore,
      double wind,
      double waves,
      double rain,
      double storm,
      double snow,
      double roof,
      double reef,
      double anemones,
      double vent) {}

  public static Map<String, Float> gains(Context c) {
    var gains = new LinkedHashMap<String, Float>();
    double wet = c.underwater ? 1 : 0, surface = (1 - wet) + wet * Math.max(0, 1 - c.depth / 6);
    put(gains, "coastal_wind", c.overworld ? (1 - wet) * (.065 + .20 * unit(c.wind)) : 0);
    put(gains, "abyssal_ocean", wet * (.10 + .16 * unit(c.depth / 24)));
    put(gains, "ocean_currents", wet * (.045 + .14 * unit(c.wind * .5 + c.waves)));
    put(gains, "beach_surf", surface * c.water * c.shore * (.12 + .12 * unit(c.waves)));
    put(
        gains,
        "open_waves",
        surface
            * c.water
            * (1 - unit(c.shore))
            * (.12 + .12 * unit(c.waves))
            * (1 - unit(c.storm)));
    put(gains, "rough_sea", surface * c.water * (.24 * unit(c.waves) + .10 * unit(c.storm)));
    double rain = unit(c.rain) * (1 - unit(c.snow)) * (c.underwater ? .12 : c.roof > .5 ? .45 : 1);
    put(gains, "rain_soft", rain * .28 * (1 - unit(c.storm)));
    put(gains, "storm_rain", rain * .42 * unit(c.storm));
    put(gains, "coral_reef", wet * .18 * unit(c.reef));
    put(gains, "open_ocean_anemones", wet * .17 * unit(c.anemones));
    put(gains, "hydrothermal_vent", c.vent * .24 * (c.underwater ? 1 : .5));
    return gains;
  }

  private static void put(Map<String, Float> map, String key, double value) {
    map.put(key, (float) Math.max(0, Math.min(.65, Double.isFinite(value) ? value : 0)));
  }

  private static double unit(double v) {
    return Math.max(0, Math.min(1, v));
  }

  public static float fade(float current, float target) {
    return current + Math.max(-.009f, Math.min(.009f, target - current));
  }
}
