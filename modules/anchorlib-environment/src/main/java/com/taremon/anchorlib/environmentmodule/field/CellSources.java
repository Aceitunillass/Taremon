package com.taremon.anchorlib.environmentmodule.field;

/** Cached 27-block survey, not per-block simulation. */
public record CellSources(
    double moisture,
    double heat,
    double cold,
    double waterFraction,
    boolean rainExposed,
    double solidFraction,
    long snowSupport,
    int waterMask) {
  public CellSources(double m, double h, double c, double w, boolean e, double solid, long snow) {
    this(m, h, c, w, e, solid, snow, w > 0 ? 0x7ffffff : 0);
  }

  public CellSources(double m, double h, double c, double w, boolean exposed) {
    this(m, h, c, w, exposed, 0, Long.MIN_VALUE);
  }

  public CellSources(double m, double h, double c, double w, boolean exposed, double solid) {
    this(m, h, c, w, exposed, solid, Long.MIN_VALUE);
  }

  public ThermalModel.Medium medium() {
    return waterFraction > .05
        ? ThermalModel.Medium.WATER
        : solidFraction > .5 ? ThermalModel.Medium.LAND : ThermalModel.Medium.AIR;
  }
}
