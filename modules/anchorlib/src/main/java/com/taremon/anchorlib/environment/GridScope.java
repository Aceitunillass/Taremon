package com.taremon.anchorlib.environment;

import java.util.Objects;
import java.util.UUID;

/** Cold-path context. A packed cell key is local to this world/dimension and Anchor. */
public record GridScope(String world, UUID anchor) {
  public GridScope {
    Objects.requireNonNull(world);
    Objects.requireNonNull(anchor);
    if (world.isBlank()) throw new IllegalArgumentException("Empty world identity");
  }
}
