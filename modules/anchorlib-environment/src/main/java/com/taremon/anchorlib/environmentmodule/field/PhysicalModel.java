package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.ScalarValue;

/** Deliberate symbolic cell-scale model, not thermodynamics. Intensities are data, not extra tags. */
public final class PhysicalModel {
  public static final int ENV_UPDATE_INTERVAL = 80,
      NORMAL_SCANS = 32,
      DEBUG_SCANS = 128,
      UPDATE_BUDGET = 112;
  public static final double RELAXATION_RATE = .25,
      MOISTURE_COUPLING = .96,
      DRY_THERMAL_COUPLING = .18,
      WET_THERMAL_COUPLING = .72;
  public static final double REACH = 2,
      MOISTURE_GAIN = 2,
      THERMAL_GAIN = 12,
      RAIN_MOISTURE = .15,
      FILTER_THRESHOLD = .90;

  public static double coupling(double waterFraction) {
    return DRY_THERMAL_COUPLING
        + (WET_THERMAL_COUPLING - DRY_THERMAL_COUPLING) * Math.max(0, Math.min(1, waterFraction));
  }

  public static double relax(double current, double target, double periods) {
    return target + (current - target) * Math.pow(1 - RELAXATION_RATE, periods);
  }

  private PhysicalModel() {}

  public static double concentration(double sources, int relevantVolume, double gain) {
    return Math.max(0, Math.min(1, relevantVolume <= 0 ? 0 : sources * gain / relevantVolume));
  }

  public static double temperature(double heat, double cold) {
    return Math.max(0, Math.min(1, .5 + .5 * (heat - cold)));
  }

  public static ScalarValue depth(double surface, double y, double bottom) {
    if (!Double.isFinite(surface) || surface <= bottom || !Double.isFinite(y) || y > surface)
      return ScalarValue.UNAVAILABLE;
    return ScalarValue.available((surface - y) / (surface - bottom));
  }

  public static ScalarValue marofygna(ScalarValue moisture, int food) {
    if (!moisture.available()) return ScalarValue.UNAVAILABLE;
    return ScalarValue.available(moisture.value() >= FILTER_THRESHOLD ? food / 1000.0 : 0);
  }

  /** Dominance is coverage, not maximum altitude. At least four columns, or all valid edge columns. */
  public static double dominantSurface(int[] candidates, int validColumns) {
    int best = Integer.MIN_VALUE, count = 0;
    for (int candidate : candidates) {
      if (candidate == Integer.MIN_VALUE) continue;
      int n = 0;
      for (int other : candidates) if (other == candidate) n++;
      if (n > count || n == count && candidate < best) {
        best = candidate;
        count = n;
      }
    }
    return count >= Math.min(4, validColumns) && validColumns > 0 ? best : Double.NaN;
  }
}
