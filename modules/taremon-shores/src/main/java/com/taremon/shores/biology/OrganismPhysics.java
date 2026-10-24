package com.taremon.shores.biology;

import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import com.taremon.anchorlib.attachment.AttachmentState;

public final class OrganismPhysics {
  private OrganismPhysics() {}

  public static boolean supported(Entity e) {
    var box = e.getBoundingBox();
    return e.level()
        .getBlockCollisions(
            e,
            new AABB(
                box.minX + .01,
                box.minY - .035,
                box.minZ + .01,
                box.maxX - .01,
                box.minY + .005,
                box.maxZ - .01))
        .iterator()
        .hasNext();
  }

  public static java.util.Optional<Vec3> floorPoint(Entity e, Vec3 point, int down) {
    var pos = net.minecraft.core.BlockPos.containing(point.x, point.y - .04, point.z);
    double width = Math.max(.03, e.getBoundingBox().getXsize() / 2 - .01);
    for (int n = 0; n <= Math.min(8, down); n++) {
      var block = pos.below(n);
      if (!e.level().hasChunkAt(block)) return java.util.Optional.empty();
      var shape = e.level().getBlockState(block).getCollisionShape(e.level(), block);
      if (shape.isEmpty()) continue;
      double y = block.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
      if (y > point.y + .04) continue;
      var at = new Vec3(point.x, y, point.z);
      if (e.level().noCollision(e, e.getBoundingBox().move(at.subtract(e.position())))
          && e.level()
              .getBlockCollisions(
                  e,
                  new AABB(
                      at.x - width, y - .035, at.z - width, at.x + width, y + .005, at.z + width))
              .iterator()
              .hasNext()) return java.util.Optional.of(at);
    }
    return java.util.Optional.empty();
  }

  public static boolean attachmentValid(Entity e, AttachmentState state) {
    if (state.mode() == AttachmentState.Mode.ENTITY)
      return e.level() instanceof net.minecraft.server.level.ServerLevel l
          && l.getEntity(state.target()) != null
          && !l.getEntity(state.target()).isRemoved();
    if (state.mode() != AttachmentState.Mode.SUBSTRATE) return false;
    var p = net.minecraft.core.BlockPos.of(state.substrate());
    return e.level().hasChunkAt(p)
        && !e.level().getBlockState(p).getCollisionShape(e.level(), p).isEmpty();
  }

  /** Buoyancy needs water under the body core. A tail/corner touching water must
   * not suspend the whole animal above a dry shore. Does not recurse into isInWater. */
  public static boolean coreInWater(Entity e) {
    var at = e.position().add(0, Math.min(.12, e.getBbHeight() * .5), 0);
    var p = net.minecraft.core.BlockPos.containing(at);
    if (!e.level().hasChunkAt(p)) return false;
    var f = e.level().getFluidState(p);
    return f.is(net.minecraft.tags.FluidTags.WATER) && at.y < p.getY() + f.getHeight(e.level(), p);
  }

  public static boolean inWater(Entity e) {
    return coreInWater(e) || EcosystemWater.wet(e);
  }

  public static Vec3 gravityVelocity(Entity e, Vec3 v, double dt) {
    if (!(dt > 0)) return Vec3.ZERO;
    if (supported(e) && v.y <= 0) return new Vec3(v.x, 0, v.z);
    double terminal = inWater(e) ? -.045 : -.5, accel = inWater(e) ? .003 : .04;
    return new Vec3(v.x * .85, Math.max(terminal, v.y - accel * dt), v.z * .85);
  }

  public static void fall(Entity e, double dt) {
    if (!(dt > 0)) return;
    var v = gravityVelocity(e, e.getDeltaMovement(), dt);
    e.setDeltaMovement(v);
    e.move(MoverType.SELF, v.scale(Math.min(3, dt)));
  }
}
