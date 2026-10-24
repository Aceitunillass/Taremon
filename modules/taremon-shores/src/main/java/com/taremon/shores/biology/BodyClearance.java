package com.taremon.shores.biology;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;

/** Rotation is movement too: check the swept orientations before publishing a larger box. */
public final class BodyClearance {
  private BodyClearance() {}

  public static float turn(Entity e, float requested, Function<Float, AABB> bounds) {
    if (e.level().isClientSide || e.tickCount == 0) return requested;
    float start = e.getYRot(), angle = Mth.wrapDegrees(requested - start), safe = start;
    int steps = Math.max(1, (int) Math.ceil(Math.abs(angle) / 5));
    for (int i = 1; i <= steps; i++) {
      float yaw = start + angle * i / steps;
      var box = bounds.apply(yaw);
      if (!e.level().noCollision(e, box.deflate(1e-6))) break;
      safe = yaw;
    }
    return safe;
  }

  /**
   * Repair a legacy intersecting body only along a short, loaded path that decreases its overlap.
   * No terrain removal, new collisions, noclip, or search outside the owning Anchor.
   */
  public static boolean recover(Entity e, java.util.function.Predicate<AABB> within) {
    var body = e.getBoundingBox();
    if (!intersects(e, body)) return false;
    Vec3 best = null;
    double bestLength = Double.POSITIVE_INFINITY;
    for (int ring = 1; ring <= 16; ring++)
      for (int x = -1; x <= 1; x++)
        for (int y = 0; y <= 1; y++)
          for (int z = -1; z <= 1; z++) {
            if (x == 0 && y == 0 && z == 0) continue;
            var delta = new Vec3(x, y, z).normalize().scale(ring * .125);
            if (delta.lengthSqr() >= bestLength) continue;
            var box = body.move(delta);
            if (!within.test(box)
                || !e.level()
                    .hasChunksAt(
                        net.minecraft.core.BlockPos.containing(box.minX, box.minY, box.minZ),
                        net.minecraft.core.BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                || !e.level().noCollision(e, box.deflate(1e-6))
                || !OrganismObstacles.clear(e, delta)) continue;
            best = delta;
            bestLength = delta.lengthSqr();
          }
    if (best == null) return false;
    e.move(net.minecraft.world.entity.MoverType.SELF, best);
    e.setDeltaMovement(Vec3.ZERO);
    return !intersects(e, e.getBoundingBox());
  }

  /** Check actual narrow-body anatomy, rather than the registry's square width at eye height. */
  public static boolean suffocating(
      Entity e, java.util.function.Predicate<net.minecraft.core.BlockPos> permitted) {
    if (e.noPhysics) return false;
    // The registry width may describe the animal's length, not a square around its eyes. Vanilla's
    // width-by-width test reaches outside the narrow physical body and even above its actual skin.
    var body = e.getBoundingBox().deflate(1e-6);
    double eyeY = Math.max(body.minY + 1e-6, Math.min(body.maxY - 1e-6, e.getEyeY()));
    var eyes = new AABB(body.minX, eyeY - 5e-7, body.minZ, body.maxX, eyeY + 5e-7, body.maxZ);
    net.minecraft.world.phys.shapes.VoxelShape eyeShape = null;
    for (var p :
        BlockPos.betweenClosed(
            net.minecraft.core.BlockPos.containing(eyes.minX, eyes.minY, eyes.minZ),
            net.minecraft.core.BlockPos.containing(eyes.maxX, eyes.maxY, eyes.maxZ))) {
      if (!e.level().hasChunkAt(p) || permitted.test(p)) continue;
      var state = e.level().getBlockState(p);
      if (!state.isSuffocating(e.level(), p)) continue;
      // Open water and air never need a VoxelShape allocation or shape intersection.
      if (eyeShape == null) eyeShape = net.minecraft.world.phys.shapes.Shapes.create(eyes);
      if (net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
              state.getCollisionShape(e.level(), p).move(p.getX(), p.getY(), p.getZ()),
              eyeShape,
              net.minecraft.world.phys.shapes.BooleanOp.AND)) return true;
    }
    return false;
  }

  private static boolean intersects(Entity e, AABB body) {
    if (e.level().getBlockCollisions(e, body.deflate(1e-6)).iterator().hasNext()) return true;
    for (var part : OrganismObstacles.nearby(e, body))
      if (OrganismObstacles.overlap(body, part) > 1e-9) return true;
    return false;
  }
}
