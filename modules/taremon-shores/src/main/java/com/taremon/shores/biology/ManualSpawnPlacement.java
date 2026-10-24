package com.taremon.shores.biology;

import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.shores.entity.FlightBody;
import com.taremon.shores.fauna.MetabolicBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Creative/manual introduction checks physical space, not ecological preferences. */
public final class ManualSpawnPlacement {
  private ManualSpawnPlacement() {}

  public static Vec3 ahead(Level level, Player player) {
    Vec3 eye = player.getEyePosition(), direction = player.getLookAngle();
    var hit =
        level.clip(
            new ClipContext(
                eye,
                eye.add(direction.scale(2)),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player));
    Vec3 at =
        hit.getType() == HitResult.Type.MISS
            ? eye.add(direction.scale(2))
            : hit.getLocation().subtract(direction.scale(.55));
    return level.hasChunkAt(BlockPos.containing(at)) ? at : null;
  }

  /** Offset by this body's actual extent on the clicked side, including long native rigs. */
  public static Vec3 onFace(Entity entity, BlockPos block, Direction face) {
    var level = entity.level();
    if (level.getFluidState(block).is(net.minecraft.tags.FluidTags.WATER))
      return Vec3.atBottomCenterOf(block).add(0, .015, 0);
    entity.setPos(Vec3.ZERO);
    var b = entity.getBoundingBox();
    double x = block.getX() + .5, y = block.getY() + .015, z = block.getZ() + .5;
    switch (face) {
      case UP -> y = block.getY() + 1 - b.minY + .015;
      case DOWN -> y = block.getY() - b.maxY - .015;
      case EAST -> x = block.getX() + 1 - b.minX + .015;
      case WEST -> x = block.getX() - b.maxX - .015;
      case SOUTH -> z = block.getZ() + 1 - b.minZ + .015;
      case NORTH -> z = block.getZ() - b.maxZ - .015;
    }
    return new Vec3(x, y, z);
  }

  public static boolean clear(ServerLevel level, Entity entity) {
    var b = entity.getBoundingBox();
    return level.hasChunksAt(
            BlockPos.containing(b.minX, b.minY, b.minZ),
            BlockPos.containing(b.maxX, b.maxY, b.maxZ))
        && level.noCollision(entity, b);
  }

  public static boolean add(ServerLevel level, Entity entity) {
    if (!clear(level, entity)) return false;
    var anchor = BiologySpawnItem.anchor(level, entity.blockPosition());
    var id = anchor == null ? null : anchor.id;
    if (entity instanceof ArticulatedBody e) e.ecosystemId = id;
    else if (entity instanceof MetabolicBody e) e.ecosystemId = id;
    else if (entity instanceof FlightBody e) e.ecosystemId = id;
    if (!level.addFreshEntity(entity)) return false;
    if (entity instanceof com.taremon.shores.entity.ModularBody e) e.manualAnchor(anchor);
    else if (entity instanceof com.taremon.shores.entity.PorousBody e) e.manualAnchor(anchor);
    if (anchor != null && entity instanceof com.taremon.anchorlib.ecology.EcologicalParticipant p)
      anchor.participants.register(p);
    return true;
  }
}
