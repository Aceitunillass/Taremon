package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.CappedAdvection;

public final class ThermalModel {
  public enum Medium {
    AIR,
    LAND,
    WATER
  }

  public static double cap(Medium m) {
    return switch (m) {
      case AIR -> .020;
      case LAND -> .010;
      case WATER -> .005;
    };
  }

  public static double solar(Medium m, double light, double depth) {
    return switch (m) {
          case AIR -> .003;
          case LAND -> .012;
          case WATER -> .002 * Math.exp(-Math.max(0, depth) * .30);
        }
        * Math.max(0, light);
  }

  public static double cooling(Medium m, double t, double target, double weather) {
    return (target - t)
            * (switch (m) {
              case AIR -> .06;
              case LAND -> .025;
              case WATER -> .012;
            })
        - Math.max(0, weather) * (m == Medium.WATER ? .001 : .003);
  }

  public static double exchange(double t, double average, double conductivity) {
    return (average - t) * Math.max(0, Math.min(.25, conductivity));
  }

  public static double evolve(
      Medium m,
      double t,
      double target,
      double light,
      double depth,
      double average,
      double weather,
      double upstream,
      double strength,
      double dt) {
    return evolve(m, t, target, light, depth, average, weather, upstream, strength, dt, 0);
  }

  public static double evolve(
      Medium m,
      double t,
      double target,
      double light,
      double depth,
      double average,
      double weather,
      double upstream,
      double strength,
      double dt,
      double source) {
    double scale = Math.max(0, Math.min(3, dt / 80));
    double delta =
        (solar(m, light, depth)
                + cooling(m, t, target, weather)
                + exchange(t, average, m == Medium.WATER ? .18 : m == Medium.LAND ? .10 : .05)
                + .08 * source)
            * scale;
    double mixed =
        CappedAdvection.scalar(
            t, upstream, Math.min(.20, Math.abs(strength) * .08 * scale), cap(m));
    delta += mixed - t;
    return Math.max(0, Math.min(1, t + Math.max(-cap(m), Math.min(cap(m), delta))));
  }

  public static double convection(double t, double avg, double cap) {
    return Math.max(-cap, Math.min(cap, (t - avg) * .8));
  }

  private ThermalModel() {}
}
