package com.taremon.shores.biology;

import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;

/** Short two-leg lift over a local block ledge. Does not alter collisions or teleport bodies. */
public final class AquaticObstacleRoute {
  private AquaticObstacleRoute() {}

  public record Lift(Vec3 ascent, Vec3 exit) {}

  public static Lift lift(Entity entity, Vec3 goal, Predicate<Vec3> validWater) {
    var body = entity.getBoundingBox();
    var diff = goal.subtract(entity.position());
    var horizontal = new Vec3(diff.x, 0, diff.z);
    if (horizontal.lengthSqr() < 1e-8) return null;
    var forward = horizontal.normalize().scale(Math.min(1.25, horizontal.length()));
    int examined = 0;
    Lift best = null;
    double shortest = Double.POSITIVE_INFINITY;
    var area = body.expandTowards(forward).inflate(.001);
    for (var shape : entity.level().getBlockCollisions(entity, area))
      for (var block : shape.toAabbs()) {
        if (++examined > 24) return best;
        if (!OrganismObstacles.hits(body, forward, block)) continue;
        double rise = block.maxY - body.minY + 1. / 32;
        if (rise <= 0 || rise > 1.25) continue;
        var direction = horizontal.normalize();
        double far = Double.NEGATIVE_INFINITY;
        for (double x : new double[] {block.minX, block.maxX})
          for (double z : new double[] {block.minZ, block.maxZ})
            far =
                Math.max(
                    far, (x - entity.getX()) * direction.x + (z - entity.getZ()) * direction.z);
        double reach =
            far
                + Math.abs(direction.x) * body.getXsize() / 2
                + Math.abs(direction.z) * body.getZsize() / 2
                + 1. / 16;
        if (reach <= 0 || reach > 4) continue;
        var across = direction.scale(reach);
        var up = new Vec3(0, rise, 0);
        var crest = entity.position().add(up);
        var beyond = crest.add(across);
        if (!validWater.test(crest)
            || !validWater.test(beyond)
            || !OrganismObstacles.clear(entity, up)) continue;
        var lifted = body.move(up);
        boolean clear = true;
        for (var obstacle : entity.level().getBlockCollisions(entity, lifted.expandTowards(across)))
          for (var box : obstacle.toAabbs())
            if (OrganismObstacles.hits(lifted, across, box)) {
              clear = false;
              break;
            }
        if (clear && rise < shortest) {
          shortest = rise;
          best = new Lift(crest, beyond);
        }
      }
    return best;
  }
}
