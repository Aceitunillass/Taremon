package com.taremon.anchorlib.overlay;

public record OverlaySelection(String registry, String metric, String filter) {
  public OverlaySelection {
    if (registry == null
        || metric == null
        || filter == null
        || registry.length() > 128
        || metric.length() > 128
        || filter.length() > 128) throw new IllegalArgumentException();
  }

  public boolean active() {
    return !metric.equals("off");
  }

  public static OverlaySelection off(String registry) {
    return new OverlaySelection(registry, "off", "");
  }
}
