package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environmentmodule.sky.SolarClimate;

/** Pure visual paths and density, all derived from the existing simulation time. */
public final class CloudMotion {
  private CloudMotion() {}

  public record Position(double x, double z, double fade) {}

  public static double coverage(double clouds, double rain) {
    return SolarClimate.unit(Math.max(clouds, SolarClimate.smooth(rain / .15)));
  }

  public static double canopy(double coverage) {
    return SolarClimate.smooth((coverage - .72) / .25);
  }

  public static Position position(
      int mode, double x, double z, double speed, double offset, double time, double extent) {
    double scale = extent / 32;
    var p = position(mode, x / scale, z / scale, speed, offset, time);
    return new Position(p.x() * scale, p.z() * scale, p.fade());
  }

  public static Position position(
      int mode, double x, double z, double speed, double offset, double time) {
    if (mode == 0) {
      double angle = time * speed * .035 + offset * Math.PI * 2, r = Math.hypot(x, z);
      return new Position(Math.cos(angle) * r, Math.sin(angle) * r, 1);
    }
    double travel = ((time * speed + offset * 64) % 64 + 64) % 64 - 32;
    double fade = SolarClimate.smooth((32 - Math.abs(travel)) / 6);
    return mode == 1 ? new Position(travel, z, fade) : new Position(x, travel, fade);
  }
}
