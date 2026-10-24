package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.core.BlockPos;

/** Existing Anchor volume, from metadata already present in the climate payload. No world or grid mutation. */
public record WaveAnchorBounds(AnchorGeometry geometry, int x, int y, int z) {
  public static WaveAnchorBounds of(LocalSkyProfile p, LocalClimateView c) {
    return !p.anchorBound() || c == null
        ? null
        : new WaveAnchorBounds(
            p.geometry(),
            (int) Math.floor(p.centerX()),
            c.anchorY(),
            (int) Math.floor(p.centerZ()));
  }

  public boolean contains(BlockPos p) {
    return geometry.contains(x, y, z, p.getX() + .5, p.getY() + .5, p.getZ() + .5);
  }

  public double ceiling() {
    return y + geometry.maxBlockExclusive();
  }

  public double clipTop(double top) {
    return Math.min(top, ceiling());
  }
}
