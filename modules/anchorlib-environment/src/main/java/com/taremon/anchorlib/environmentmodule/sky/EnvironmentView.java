package com.taremon.anchorlib.environmentmodule.sky;

/** Compact state/clock snapshot. Client predicts at most ten world ticks, including fade. */
public record EnvironmentView(
    long sun,
    boolean moonInstalled,
    double moonFade,
    double time,
    double speed,
    double windX,
    double windZ,
    double temperature,
    int weather,
    double snow,
    double marineSnow,
    double moonFadeAhead,
    int tideMode,
    int waveMode,
    long forcedLightning) {
  public EnvironmentView(
      long sun,
      boolean installed,
      double fade,
      double time,
      double speed,
      double wx,
      double wz,
      double temp,
      int weather,
      double snow,
      double marineSnow) {
    this(
        sun,
        installed,
        fade,
        time,
        speed,
        wx,
        wz,
        temp,
        weather,
        snow,
        marineSnow,
        fade,
        0,
        0,
        -100000);
  }

  public double clock(double elapsed) {
    return time + Math.max(0, Math.min(10, elapsed)) * speed;
  }

  public double fade(double elapsed) {
    return moonFade + (moonFadeAhead - moonFade) * Math.max(0, Math.min(10, elapsed)) / 10;
  }

  public double moonAngle(double elapsed) {
    return switch (tideMode) {
      case 1 -> 0;
      case 2 -> Math.PI / 2;
      case 3 -> 3 * Math.PI / 4;
      case 4 -> Math.PI / 4;
      default -> OrbitalState.angle(clock(elapsed));
    };
  }

  public double tide(double elapsed) {
    return .5 + .5 * Math.cos(2 * moonAngle(elapsed));
  }

  public double tideVisual(double elapsed) {
    return Math.round(tide(elapsed) * 8) / 8.;
  }

  public double waveAmplitude(double elapsed) {
    return switch (waveMode) {
      case 1 -> .10;
      case 2 -> .25;
      case 3 -> .45;
      case 4 -> .65;
      default -> WaveModel.amplitude(weather, (long) (clock(elapsed) / 5600));
    };
  }

  public LocalLightning.Strike strike(double elapsed) {
    double now = clock(elapsed);
    if (now >= forcedLightning && now - forcedLightning < 15)
      return new LocalLightning.Strike(
          -forcedLightning - 1,
          LocalLightning.mix(sun ^ forcedLightning),
          now - forcedLightning,
          false,
          9,
          2);
    return weather == 3
        ? LocalLightning.at(sun, now)
        : new LocalLightning.Strike(0, 0, -1, false, 0, 0);
  }
}
