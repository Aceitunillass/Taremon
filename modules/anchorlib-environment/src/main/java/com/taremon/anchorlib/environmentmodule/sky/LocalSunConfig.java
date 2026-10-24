package com.taremon.anchorlib.environmentmodule.sky;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class LocalSunConfig {
  public static final ModConfigSpec SPEC;
  public static final ModConfigSpec.IntValue DAY_LENGTH;
  public static final ModConfigSpec.DoubleValue RADIUS,
      TRANSITION,
      CLOUD_ATTENUATION,
      WATER_ATTENUATION,
      SOLAR_THERMAL,
      WEATHER_COOLING,
      RAIN_MOISTURE,
      RAIN_RETENTION;
  private static final java.util.Map<SolarClimate.Season, java.util.List<ModConfigSpec.DoubleValue>>
      SEASONS = new java.util.EnumMap<>(SolarClimate.Season.class);

  static {
    var b = new ModConfigSpec.Builder();
    b.push("localSun");
    DAY_LENGTH =
        b.comment("Simulation ticks per local day. Defaults apply to newly placed suns.")
            .defineInRange("localDayLengthTicks", 5600, 20, 2400000);
    RADIUS =
        b.comment(
                "Standalone sun radius only. Anchor-bound suns use the real Anchor footprint instead.")
            .defineInRange("radius", 36.0, 1.0, 1024.0);
    TRANSITION =
        b.comment("Extra exterior smoothstep transition band, in blocks.")
            .defineInRange("transitionDistance", 12.0, 1.0, 1024.0);
    CLOUD_ATTENUATION = b.defineInRange("cloudLightAttenuation", .55, 0., 1.);
    WATER_ATTENUATION =
        b.comment(
                "Continuous optical absorption per metre. Scale: 12 blocks = 9.5 metres; clear-water approximation, not a spectral PAR simulation. Replaces the old per-block key.")
            .defineInRange(
                "waterLightAttenuationPerMetre",
                SolarClimate.CLEAR_WATER_ATTENUATION_PER_METRE,
                0.,
                2.);
    SOLAR_THERMAL = b.defineInRange("solarTemperatureBiasAmplitude", .08, 0., 1.);
    WEATHER_COOLING = b.defineInRange("weatherCooling", .06, 0., 1.);
    RAIN_MOISTURE = b.defineInRange("rainMoistureStrength", .25, 0., 1.);
    RAIN_RETENTION = b.defineInRange("rainMoistureDecayTicks", 2400., 1., 240000.);
    double[][] defaults = {
      {.75, .95, -.05, .10, .52, .58, .30, 300, 1200, .25, .60, .20, .55},
      {.90, 1, .10, .30, .60, .68, .12, 200, 700, .20, .50, .05, .35},
      {.55, .85, -.10, .05, .48, .55, .65, 600, 2200, .45, 1, .55, .90},
      {.45, .75, -.30, -.10, .32, .42, .35, 400, 1600, .30, .75, .30, .70}
    };
    String[] names = {
      "lightPeakMin",
      "lightPeakMax",
      "tempBiasMin",
      "tempBiasMax",
      "dayFractionMin",
      "dayFractionMax",
      "rainChancePerDay",
      "rainDurationMin",
      "rainDurationMax",
      "rainIntensityMin",
      "rainIntensityMax",
      "cloudinessMin",
      "cloudinessMax"
    };
    for (var season : SolarClimate.Season.values()) {
      b.push(season.name().toLowerCase(java.util.Locale.ROOT));
      var values = new java.util.ArrayList<ModConfigSpec.DoubleValue>();
      double[] d = defaults[season.ordinal()];
      for (int i = 0; i < names.length; i++)
        values.add(
            b.defineInRange(
                names[i],
                d[i],
                i == 2 || i == 3 ? -1. : i == 4 || i == 5 ? .1 : 0.,
                i == 7 || i == 8 ? 240000. : i == 4 || i == 5 ? .9 : 1.));
      SEASONS.put(season, values);
      b.pop();
    }
    b.pop();
    SPEC = b.build();
  }

  public static SolarClimate.SeasonProfile season(SolarClimate.Season season) {
    var v = SEASONS.get(season);
    return new SolarClimate.SeasonProfile(
        new SolarClimate.Range(v.get(0).get(), v.get(1).get()),
        new SolarClimate.Range(v.get(2).get(), v.get(3).get()),
        new SolarClimate.Range(v.get(4).get(), v.get(5).get()),
        v.get(6).get(),
        new SolarClimate.Range(v.get(7).get(), v.get(8).get()),
        new SolarClimate.Range(v.get(9).get(), v.get(10).get()),
        new SolarClimate.Range(v.get(11).get(), v.get(12).get()));
  }
}
