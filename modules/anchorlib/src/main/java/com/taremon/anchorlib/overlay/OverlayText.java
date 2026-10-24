package com.taremon.anchorlib.overlay;

import java.util.Objects;

/** Translation key plus readable fallback, without a client dependency. */
public record OverlayText(String key, String fallback) {
  public OverlayText {
    Objects.requireNonNull(key);
    Objects.requireNonNull(fallback);
  }
}
