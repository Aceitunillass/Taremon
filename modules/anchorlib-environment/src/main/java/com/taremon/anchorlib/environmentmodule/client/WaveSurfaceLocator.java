package com.taremon.anchorlib.environmentmodule.client;

import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Heightmaps are hints: raw terrain editors can leave them stale. Survey only loaded Anchor columns. */
public final class WaveSurfaceLocator {
  public static final int NONE = Integer.MIN_VALUE;

  public static int find(LevelChunk chunk, WaveAnchorBounds bounds, int x, int z) {
    int min = Math.max(chunk.getMinBuildHeight(), bounds.y() + bounds.geometry().minBlock());
    int max =
        Math.min(
            chunk.getMaxBuildHeight() - 1, bounds.y() + bounds.geometry().maxBlockExclusive() - 1);
    var pos = new BlockPos.MutableBlockPos(x, 0, z);
    return find(
        chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15),
        min,
        max,
        y -> bounds.contains(pos.setY(y)),
        y -> chunk.getFluidState(pos.setY(y)).is(FluidTags.WATER));
  }

  static int find(int hint, int min, int max, IntPredicate inside, IntPredicate water) {
    if (min > max) return NONE;
    if (hint >= min && hint <= max && inside.test(hint) && exposed(hint, water)) return hint;
    for (int y = max; y >= min; y--) if (inside.test(y) && exposed(y, water)) return y;
    return NONE;
  }

  private static boolean exposed(int y, IntPredicate water) {
    return water.test(y) && !water.test(y + 1);
  }

  private WaveSurfaceLocator() {}
}
