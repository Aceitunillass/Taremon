package com.taremon.anchorlib.environmentmodule.field;

import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** Loaded chunks only. Block/chunk edits invalidate all dependent rays immediately. */
public final class BarrierLightTrace {
  private BarrierLightTrace() {}

  private static final WeakHashMap<ServerLevel, Long> EPOCH = new WeakHashMap<>();

  public static long epoch(ServerLevel level) {
    return EPOCH.getOrDefault(level, 0L);
  }

  public static void changed(ServerLevel level) {
    EPOCH.put(level, epoch(level) + 1);
  }

  private static net.minecraft.world.level.block.state.BlockState state(
      ServerLevel level, BlockPos pos) {
    var c = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    return c == null ? null : c.getBlockState(pos);
  }

  public static boolean ceiling(ServerLevel level, BlockPos target) {
    var p = new BlockPos.MutableBlockPos(target.getX(), target.getY(), target.getZ());
    for (int y = target.getY(); y < level.getMaxBuildHeight(); y++) {
      var s = state(level, p.setY(y));
      if (s == null) return false;
      if (s.getBlock() instanceof LightBarrier) return true;
      if (s.getLightBlock(level, p) >= 15) return false;
    }
    return false;
  }

  public static boolean crosses(ServerLevel level, BlockPos source, BlockPos target) {
    return BlockGetter.traverseBlocks(
        Vec3.atCenterOf(source),
        Vec3.atCenterOf(target),
        level,
        (l, p) -> {
          var s = state(l, p);
          return s == null || s.getBlock() instanceof LightBarrier ? Boolean.TRUE : null;
        },
        l -> Boolean.FALSE);
  }

  public static double resolve(
      double original, boolean ceiling, boolean sourcePresent, boolean sourceBlocked) {
    if (sourcePresent) return sourceBlocked ? 0 : ceiling ? 1 : original;
    return ceiling ? 0 : original;
  }
}
