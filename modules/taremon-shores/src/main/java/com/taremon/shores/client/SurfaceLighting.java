package com.taremon.shores.client;

import net.minecraft.core.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.client.renderer.LevelRenderer;

/** Sample the exposed side, never the opaque support block containing the attachment origin. */
public final class SurfaceLighting {
  private SurfaceLighting() {}

  public static BlockPos samplePoint(Vec3 origin, Direction normal) {
    return BlockPos.containing(
        origin.add(normal.getStepX() * .125, normal.getStepY() * .125, normal.getStepZ() * .125));
  }

  public static int light(Level level, Vec3 origin, Direction normal, int fallback) {
    var p = samplePoint(origin, normal);
    return level.hasChunkAt(p) ? LevelRenderer.getLightColor(level, p) : fallback;
  }
}
