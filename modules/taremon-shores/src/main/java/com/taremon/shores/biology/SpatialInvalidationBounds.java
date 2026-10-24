package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.AnchorGeometry;
import net.minecraft.core.BlockPos;

/** Conservative rejection only: the existing seven-neighbor/cell invalidation still makes every exact decision. */
public final class SpatialInvalidationBounds {
  private SpatialInvalidationBounds() {}

  public static boolean mayIntersect(AnchorGeometry geometry, BlockPos origin, BlockPos changed) {
    double margin = geometry.sideBlocks() / 2. + 2;
    return Math.abs((double) changed.getX() - origin.getX()) <= margin
        && Math.abs((double) changed.getY() - origin.getY()) <= margin
        && Math.abs((double) changed.getZ() - origin.getZ()) <= margin;
  }
}
