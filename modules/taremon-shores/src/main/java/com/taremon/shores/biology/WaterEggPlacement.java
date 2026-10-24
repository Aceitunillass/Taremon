package com.taremon.shores.biology;

import net.minecraft.world.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.tags.FluidTags;

/** Aiming from inside water must not require a solid support or a distant exposed fluid face. */
public final class WaterEggPlacement {
  public static Vec3 ahead(Level l, Player p) {
    if (!p.isUnderWater()) return null;
    var eye = p.getEyePosition();
    var end = eye.add(p.getLookAngle().scale(2));
    var hit =
        l.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    if (hit.getType() != HitResult.Type.MISS)
      end = hit.getLocation().subtract(p.getLookAngle().scale(.55));
    return l.hasChunkAt(net.minecraft.core.BlockPos.containing(end))
            && l.getFluidState(net.minecraft.core.BlockPos.containing(end)).is(FluidTags.WATER)
        ? end
        : null;
  }

  private WaterEggPlacement() {}
}
