package com.taremon.anchorlib.environmentmodule.sky;

/** Pure camera appearance; never changes block position, light engine or solar ecology. */
public final class LocalSunVisual {
  private LocalSunVisual() {}

  public static double bob(double ticks) {
    return .075 * Math.sin(ticks * Math.PI / 90);
  }

  public static double glow(double intensity, double visibility, double ticks) {
    return (.12 + .88 * intensity) * visibility * (.96 + .04 * Math.sin(ticks * Math.PI / 60));
  }

  public static double surface(double intensity) {
    return .88 + .12 * Math.clamp(intensity, 0, 1);
  }

  public static double opacity(double intensity, double visibility) {
    return (.82 + .13 * Math.clamp(intensity, 0, 1)) * Math.clamp(visibility, 0, 1);
  }
}
