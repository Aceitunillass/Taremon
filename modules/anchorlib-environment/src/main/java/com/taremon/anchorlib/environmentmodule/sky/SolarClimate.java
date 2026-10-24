package com.taremon.anchorlib.environmentmodule.sky;

import com.taremon.anchorlib.environmentmodule.EnvironmentAnchor;
import com.taremon.anchorlib.environmentmodule.EnvironmentHosts;
import java.util.*;

/** Optional Anchor module: all dates, weather and radiation derive from the existing simulation clock. */
public final class SolarClimate {
  public enum Season {
    SPRING,
    SUMMER,
    RAINY,
    WINTER
  }

  public enum Phase {
    DAWN,
    DAY,
    DUSK,
    NIGHT
  }

  public enum CircadianAffinity {
    DIURNAL,
    NOCTURNAL,
    CREPUSCULAR,
    WEAK,
    NONE
  }

  public record Range(double low, double high) {
    public double sample(Random r) {
      return Math.min(low, high) + r.nextDouble() * Math.abs(high - low);
    }
  }

  public record SeasonProfile(
      Range lightPeak,
      Range tempBias,
      Range dayFraction,
      double rainChance,
      Range rainDuration,
      Range rainIntensity,
      Range cloudiness) {}

  public record DailyWeatherProfile(
      long day,
      Season season,
      double lightPeak,
      double tempBias,
      double dayFraction,
      double cloudiness,
      long rainStart,
      long rainDuration,
      double rainIntensity) {}

  public record State(
      double simulationTicks,
      double speed,
      int dayLength,
      double dayProgress,
      long year,
      int month,
      int day,
      Season season,
      Phase phase,
      double daylight,
      double output,
      double temperatureBias,
      double rain,
      double cloudiness,
      double rainMoisture) {}

  public record Appearance(double r, double g, double b, double intensity) {}

  private final EnvironmentAnchor anchor;
  private final int length;
  private State cachedState;
  private long cachedUnits = Long.MIN_VALUE;
  private int cachedRate = -1, cachedDelta = -1;
  private long cachedDebug = -1;
  private final Map<Long, DailyWeatherProfile> days = new LinkedHashMap<>();

  public SolarClimate(EnvironmentAnchor anchor, int length) {
    this.anchor = anchor;
    this.length = length;
  }

  private static long mix(long v) {
    v = (v ^ (v >>> 30)) * 0xbf58476d1ce4e5b9L;
    v = (v ^ (v >>> 27)) * 0x94d049bb133111ebL;
    return v ^ (v >>> 31);
  }

  public int dayLength() {
    return length;
  }

  public DailyWeatherProfile daily(long day) {
    var value = days.get(day);
    if (value == null) {
      while (days.size() >= 8) days.remove(days.keySet().iterator().next());
      value = generate(anchor.id(), day, length, LocalSunConfig.season(season(day)));
      days.put(day, value);
    }
    return value;
  }

  public static Season season(long day) {
    return Season.values()[(int) Math.floorMod(day, 360) / 90];
  }

  public static DailyWeatherProfile generate(UUID id, long day, int length, SeasonProfile p) {
    var random = new Random(mix(id.getMostSignificantBits() ^ id.getLeastSignificantBits() ^ day));
    double peak = p.lightPeak.sample(random),
        temp = p.tempBias.sample(random),
        fraction = p.dayFraction.sample(random),
        cloud = p.cloudiness.sample(random);
    boolean raining = random.nextDouble() < p.rainChance * (.5 + .5 * cloud);
    long duration = Math.min(length - 1, Math.max(1, Math.round(p.rainDuration.sample(random)))),
        start = (long) (random.nextDouble() * Math.max(1, length - duration));
    double intensity = p.rainIntensity.sample(random);
    return new DailyWeatherProfile(
        day,
        season(day),
        peak,
        temp,
        fraction,
        cloud,
        raining ? start : -1,
        duration,
        raining ? intensity : 0);
  }

  public State state() {
    if (cachedState != null
        && cachedUnits == anchor.clock().units()
        && cachedRate == anchor.clock().rate()
        && cachedDelta == anchor.clock().deltaUnits()
        && cachedDebug == anchor.debugEnvironment().revision) return cachedState;
    cachedDebug = anchor.debugEnvironment().revision;
    cachedUnits = anchor.clock().units();
    cachedRate = anchor.clock().rate();
    cachedDelta = anchor.clock().deltaUnits();
    double ticks = anchor.clock().units() / 2.;
    long absolute = (long) Math.floor(ticks / length);
    var d = daily(absolute);
    double progress = (ticks % length) / length,
        light = daylight(progress, d.dayFraction),
        rain = rain(d, ticks - absolute * length),
        moisture = 0;
    for (long day = Math.max(0, absolute - 3); day <= absolute; day++)
      moisture +=
          moisture(
              daily(day),
              ticks - day * length,
              LocalSunConfig.RAIN_RETENTION.get(),
              LocalSunConfig.RAIN_MOISTURE.get());
    double cloud = anchor.debugEnvironment().cloudiness(d.cloudiness);
    rain = anchor.debugEnvironment().rain(rain);
    if (anchor.debugEnvironment().weather != DebugEnvironment.WeatherOverride.AUTO)
      moisture =
          anchor.debugEnvironment().retainedRainMoisture
              * Math.exp(
                  -Math.max(0, ticks - anchor.debugEnvironment().weatherSinceUnits / 2.)
                      / LocalSunConfig.RAIN_RETENTION.get());
    if (anchor.debugEnvironment().weather == DebugEnvironment.WeatherOverride.RAIN)
      moisture +=
          LocalSunConfig.RAIN_MOISTURE.get()
              * .75
              * (-Math.expm1(
                  -Math.max(0, ticks - anchor.debugEnvironment().weatherSinceUnits / 2.) / 200));
    double bias =
        d.tempBias
            - LocalSunConfig.WEATHER_COOLING.get() * (.3 * cloud + rain)
            + LocalSunConfig.SOLAR_THERMAL.get() * (light - .5);
    return cachedState =
        new State(
            ticks,
            anchor.simulationLoaded() ? anchor.clock().speed() : 0,
            length,
            progress,
            absolute / 360 + 1,
            (int) (absolute % 360 / 30) + 1,
            (int) (absolute % 30) + 1,
            d.season,
            phase(progress, d.dayFraction),
            light,
            light
                * d.lightPeak
                * (1 - LocalSunConfig.CLOUD_ATTENUATION.get() * cloud)
                * (1 - .25 * rain),
            bias,
            rain,
            cloud,
            unit(moisture));
  }

  public static double unit(double x) {
    return Double.isFinite(x) ? Math.max(0, Math.min(1, x)) : 0;
  }

  public static double smooth(double x) {
    x = unit(x);
    return x * x * (3 - 2 * x);
  }

  /** Clock midnight is 0, midday .5. Photoperiod varies without changing calendar time. */
  public static double daylight(double progress, double fraction) {
    double distance = Math.abs(progress - .5), half = fraction / 2;
    return distance >= half ? 0 : Math.sin(Math.PI * (progress - (.5 - half)) / fraction);
  }

  public static Phase phase(double p, double fraction) {
    double dawn = .5 - fraction / 2, dusk = .5 + fraction / 2, edge = .04;
    return p < dawn - edge || p > dusk + edge
        ? Phase.NIGHT
        : p < dawn + edge ? Phase.DAWN : p > dusk - edge ? Phase.DUSK : Phase.DAY;
  }

  public static double angle(double progress, double fraction) {
    double dawn = .5 - fraction / 2, dusk = .5 + fraction / 2;
    if (progress >= dawn && progress <= dusk) {
      double a = (progress - .5) / fraction * .5;
      return (a + 1) % 1;
    }
    double night = progress > dusk ? progress - dusk : progress + 1 - dusk;
    return .25 + night / (1 - fraction) * .5;
  }

  public static double rain(DailyWeatherProfile p, double elapsed) {
    if (p.rainStart < 0) return 0;
    double age = elapsed - p.rainStart;
    return p.rainIntensity
        * smooth(age / Math.min(80, p.rainDuration / 3.))
        * smooth((p.rainDuration - age) / Math.min(80, p.rainDuration / 3.));
  }

  public static double moisture(
      DailyWeatherProfile p, double elapsed, double retention, double strength) {
    if (p.rainStart < 0 || elapsed <= p.rainStart) return 0;
    double active = Math.min(p.rainDuration, elapsed - p.rainStart),
        after = Math.max(0, elapsed - p.rainStart - p.rainDuration);
    return strength * p.rainIntensity * (-Math.expm1(-active / 200)) * Math.exp(-after / retention);
  }

  /** One continuous optical curve from the surface; normalized geometric Depth is not a second absorption term. */
  public static final double METRES_PER_BLOCK = 9.5 / 12.0;

  public static final double CLEAR_WATER_ATTENUATION_PER_METRE = .03;

  public static double effectiveLight(
      double output,
      double depth,
      double waterDepth,
      double exposure,
      boolean underwater,
      double attenuation) {
    if (unit(output) == 0 || unit(exposure) == 0) return 0;
    return unit(output)
        * unit(exposure)
        * (underwater
            ? Math.exp(-Math.max(0, waterDepth) * METRES_PER_BLOCK * Math.max(0, attenuation))
            : 1);
  }

  /** Continuous midnight platinum -> lilac -> purple -> dawn red -> orange -> midday gold. */
  public static Appearance appearance(double progress) {
    double[][] stops = {
      {0, .84, .9, 1, .32},
      {.12, .66, .43, .9, .22},
      {.20, .32, .12, .55, .12},
      {.25, 1, .18, .12, .45},
      {.32, 1, .52, .12, .75},
      {.5, 1, .96, .78, 1},
      {.68, 1, .57, .16, .8},
      {.75, 1, .18, .10, .5},
      {.82, .76, .52, .64, .3},
      {1, .84, .9, 1, .32}
    };
    progress = progress - Math.floor(progress);
    for (int i = 1; i < stops.length; i++)
      if (progress <= stops[i][0]) {
        var a = stops[i - 1];
        var b = stops[i];
        double f = smooth((progress - a[0]) / (b[0] - a[0]));
        return new Appearance(
            a[1] + (b[1] - a[1]) * f,
            a[2] + (b[2] - a[2]) * f,
            a[3] + (b[3] - a[3]) * f,
            a[4] + (b[4] - a[4]) * f);
      }
    throw new IllegalStateException();
  }
}
