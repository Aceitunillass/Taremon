package com.taremon.shores.client;

import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.overlay.ScalarMetric;

/** Source-compatible palette lookup; registered definitions are authoritative. */
public final class HeatmapPalette {
  private HeatmapPalette() {}

  private static ScalarMetric<?> metric(String id) {
    if (ShoreOverlays.REGISTRY.metric(id) instanceof ScalarMetric<?> s) return s;
    throw new IllegalArgumentException();
  }

  public static int color(String metric, double value) {
    return metric(metric).color(value);
  }

  public static int overlayColor(String metric, double value) {
    return metric(metric).rgba(value);
  }
}
