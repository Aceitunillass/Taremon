package com.taremon.anchorlib.environmentmodule.sky;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Small interpolated client sample of the server-owned clock and cached weather, never a second calendar. */
public record LocalClimateView(
    long sunPosition,
    int anchorY,
    double simulationTicks,
    double speed,
    int dayLength,
    double dayFraction,
    double lightPeak,
    double cloudiness,
    long rainStart,
    long rainDuration,
    double rainIntensity) {
  public double time(double elapsed) {
    return simulationTicks + Math.max(0, Math.min(10, elapsed)) * speed;
  }

  public double progress(double elapsed) {
    return time(elapsed) % dayLength / dayLength;
  }

  public double daylight(double elapsed) {
    return SolarClimate.daylight(progress(elapsed), dayFraction);
  }

  public double angle(double elapsed) {
    return SolarClimate.angle(progress(elapsed), dayFraction);
  }

  public double rain(double elapsed) {
    if (rainStart == -2) return rainIntensity;
    double t = time(elapsed) % dayLength;
    var p =
        new SolarClimate.DailyWeatherProfile(
            0,
            SolarClimate.Season.SPRING,
            lightPeak,
            0,
            dayFraction,
            cloudiness,
            rainStart,
            rainDuration,
            rainIntensity);
    return SolarClimate.rain(p, t);
  }

  public double blend(LocalSkyProfile p, double x, double y, double z) {
    double
        horizontal =
            AnchorSkyBoundary.outsideDistance(p.geometry(), x - p.centerX(), z - p.centerZ()),
        vertical = Math.max(0, Math.abs(y - (anchorY + .5)) - p.geometry().sideBlocks() / 2.),
        t = SolarClimate.unit(Math.hypot(horizontal, vertical) / p.transitionRadius());
    return 1 - SolarClimate.smooth(t);
  }

  public boolean contains(LocalSkyProfile p, double x, double y, double z) {
    return p.geometry()
        .contains((int) Math.floor(p.centerX()), anchorY, (int) Math.floor(p.centerZ()), x, y, z);
  }
}
