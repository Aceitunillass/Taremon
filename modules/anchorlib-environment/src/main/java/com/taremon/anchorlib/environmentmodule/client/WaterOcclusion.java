package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

/** Revalidate visual free space even while the cached surface survey is stale. */
public final class WaterOcclusion {
  public static boolean openColumn(BlockGetter world, BlockPos start, double top) {
    if (!Double.isFinite(top)) return false;
    for (int y = start.getY(); y <= Math.floor(top - 1e-6); y++) {
      var at = start.atY(y);
      var shape = world.getBlockState(at).getCollisionShape(world, at);
      if (!shape.isEmpty())
        for (var box : shape.toAabbs())
          if (y + box.minY < top - 1e-6 && y + box.maxY > start.getY() + 1e-6) return false;
    }
    return true;
  }

  private WaterOcclusion() {}
}
