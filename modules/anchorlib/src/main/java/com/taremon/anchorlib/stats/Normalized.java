package com.taremon.anchorlib.stats;

import java.util.Locale;

public final class Normalized {
  private Normalized() {}

  public static double score(double raw, double maximum) {
    if (maximum <= 0 || !Double.isFinite(maximum) || !Double.isFinite(raw)) return 0;
    return Math.max(0, Math.min(1, raw / maximum));
  }

  public static String format(double value) {
    return String.format(Locale.ROOT, "%.2f", score(value, 1));
  }
}
