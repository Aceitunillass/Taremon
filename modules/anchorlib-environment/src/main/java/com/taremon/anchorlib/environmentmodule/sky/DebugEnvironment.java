package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.nbt.CompoundTag;

/** Operator state scoped to an Anchor, never an environmental stock. */
public final class DebugEnvironment {
  public enum WeatherOverride {
    AUTO,
    CLEAR,
    CLOUDY,
    RAIN,
    SNOW,
    STORM
  }

  public enum TideOverride {
    AUTO,
    HIGH,
    LOW,
    FLOOD,
    EBB
  }

  public enum WaveOverride {
    AUTO,
    CALM,
    NORMAL,
    STRONG,
    STORM
  }

  public enum WindOverride {
    AUTO,
    N,
    S,
    E,
    W,
    NONE
  }

  public TideOverride tide = TideOverride.AUTO;
  public WaveOverride waves = WaveOverride.AUTO;
  public WindOverride wind = WindOverride.AUTO;
  public double windAdjustment;
  public boolean thermalFlow = true;
  public long forcedLightning = -100000;
  public WeatherOverride weather = WeatherOverride.AUTO;
  public double lightMultiplier = 1, temperatureOffset;
  public long weatherSinceUnits;
  public double retainedRainMoisture;
  public long revision;

  public void weather(WeatherOverride value, long units) {
    weather(value, units, 0);
  }

  public void weather(WeatherOverride value, long units, double moisture) {
    if (weather == value) return;
    retainedRainMoisture = SolarClimate.unit(moisture);
    weather = value;
    weatherSinceUnits = units;
    if (value == WeatherOverride.STORM) forcedLightning = units / 2;
    revision++;
  }

  public void light(double value) {
    lightMultiplier = Double.isFinite(value) ? Math.max(.25, Math.min(2, value)) : 1;
    revision++;
  }

  public void temperature(double value) {
    temperatureOffset = Double.isFinite(value) ? Math.max(-.5, Math.min(.5, value)) : 0;
    revision++;
  }

  public void reset() {
    tide = TideOverride.AUTO;
    waves = WaveOverride.AUTO;
    wind = WindOverride.AUTO;
    windAdjustment = 0;
    thermalFlow = true;
    weather = WeatherOverride.AUTO;
    lightMultiplier = 1;
    temperatureOffset = 0;
    revision++;
  }

  public double cloudiness(double normal) {
    return switch (weather) {
      case AUTO -> normal;
      case CLEAR -> .05;
      case CLOUDY -> .75;
      case RAIN, SNOW -> .90;
      case STORM -> .98;
    };
  }

  public double snow(double temperature) {
    return weather == WeatherOverride.SNOW
        ? 1
        : weather == WeatherOverride.STORM || weather == WeatherOverride.RAIN
            ? 0
            : SolarClimate.unit((.32 - temperature) / .08);
  }

  public double rain(double normal) {
    return switch (weather) {
      case AUTO -> normal;
      case CLEAR, CLOUDY -> 0;
      case RAIN, SNOW -> .75;
      case STORM -> 1;
    };
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putString("WeatherOverride", weather.name());
    t.putDouble("LightMultiplier", lightMultiplier);
    t.putDouble("TemperatureOffset", temperatureOffset);
    t.putLong("WeatherSinceUnits", weatherSinceUnits);
    t.putDouble("RetainedRainMoisture", retainedRainMoisture);
    t.putString("TideOverride", tide.name());
    t.putString("WaveOverride", waves.name());
    t.putString("WindOverride", wind.name());
    t.putDouble("WindAdjustment", windAdjustment);
    t.putBoolean("ThermalFlow", thermalFlow);
    return t;
  }

  public void load(CompoundTag t) {
    try {
      tide = TideOverride.valueOf(t.getString("TideOverride"));
    } catch (IllegalArgumentException e) {
    }
    try {
      waves = WaveOverride.valueOf(t.getString("WaveOverride"));
    } catch (IllegalArgumentException e) {
    }
    try {
      wind = WindOverride.valueOf(t.getString("WindOverride"));
    } catch (IllegalArgumentException e) {
    }
    windAdjustment = Math.max(-1, Math.min(1, t.getDouble("WindAdjustment")));
    thermalFlow = !t.contains("ThermalFlow") || t.getBoolean("ThermalFlow");
    try {
      weather = WeatherOverride.valueOf(t.getString("WeatherOverride"));
    } catch (IllegalArgumentException e) {
      weather = WeatherOverride.AUTO;
    }
    light(t.contains("LightMultiplier") ? t.getDouble("LightMultiplier") : 1);
    temperature(t.getDouble("TemperatureOffset"));
    weatherSinceUnits = Math.max(0, t.getLong("WeatherSinceUnits"));
    retainedRainMoisture = SolarClimate.unit(t.getDouble("RetainedRainMoisture"));
  }
}
