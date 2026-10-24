package com.taremon.anchorlib.overlay;

/** Presentation only. Zero radius means the complete retained Anchor; physical state is untouched. */
public record OverlayView(int radius, boolean boundaries, boolean xray, boolean arrowLod) {
  public static final OverlayView DEFAULT = new OverlayView(24, true, true, true);

  public OverlayView {
    if (radius != 0 && radius != 16 && radius != 24 && radius != 32 && radius != 48)
      throw new IllegalArgumentException("Overlay range: 16/24/32/48/full");
  }

  public String rangeLabel() {
    return radius == 0 ? "Full" : radius + " blocks";
  }

  public OverlayView withRadius(int r) {
    return new OverlayView(r, boundaries, xray, arrowLod);
  }
}
