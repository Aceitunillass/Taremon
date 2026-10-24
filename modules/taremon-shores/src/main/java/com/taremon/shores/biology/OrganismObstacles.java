package com.taremon.shores.biology;

import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.ForagingBody;
import java.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;

/** Local physical obstacles shared by route planning and movement. Never scans the Anchor. */
public final class OrganismObstacles {
  private OrganismObstacles() {}

  public static boolean buried(Entity e) {
    return e instanceof ArticulatedBody c && c.burial() >= .95f
        || e instanceof ForagingBody n && (n.fullyBuried() || n.ray() && n.burial() >= .95f);
  }

  public static boolean solid(Entity e) {
    return e.isAlive() && !buried(e) && e.canBeCollidedWith();
  }

  public static boolean feedingContact(Entity a, Entity b) {
    return a instanceof ForagingBody whale && whale.entraining(b)
        || b instanceof ForagingBody other && other.entraining(a);
  }

  public static boolean blocks(Entity mover, Entity other) {
    return mover != other
        && !CoordinatedScene.contactAllowed(mover, other)
        && !feedingContact(mover, other)
        && !(mover instanceof ArticulatedBody c && c.shellContactApproach(other))
        && !buried(mover)
        && solid(other)
        && !SkinColonies.attachedTo(mover, other)
        && !SkinColonies.attachedTo(other, mover);
  }

  public static List<AABB> nearby(Entity mover, AABB area) {
    var out = new ArrayList<AABB>();
    for (var other : mover.level().getEntities(mover, area, e -> blocks(mover, e))) {
      if (other instanceof CompoundCollisionBody body) {
        for (var part : body.rigidCollisionBoxes()) if (part.intersects(area)) out.add(part);
      } else out.add(other.getBoundingBox());
    }
    return out;
  }

  public static double overlap(AABB a, AABB b) {
    return Math.max(0, Math.min(a.maxX, b.maxX) - Math.max(a.minX, b.minX))
        * Math.max(0, Math.min(a.maxY, b.maxY) - Math.max(a.minY, b.minY))
        * Math.max(0, Math.min(a.maxZ, b.maxZ) - Math.max(a.minZ, b.minZ));
  }

  /** Continuous swept box; allows escape from an existing overlap only when overlap decreases. */
  public static boolean hits(AABB body, Vec3 delta, AABB obstacle) {
    body = body.deflate(1e-6);
    double initial = overlap(body, obstacle);
    if (initial > 0) {
      var moved = body.move(delta);
      double after = overlap(moved, obstacle);
      return after > initial + 1e-12
          || Math.abs(after - initial) < 1e-12
              && moved.getCenter().distanceToSqr(obstacle.getCenter())
                  < body.getCenter().distanceToSqr(obstacle.getCenter()) - 1e-12;
    }
    double enter = 0, exit = 1;
    for (int i = 0; i < 3; i++) {
      double lo = i == 0 ? body.minX : i == 1 ? body.minY : body.minZ;
      double hi = i == 0 ? body.maxX : i == 1 ? body.maxY : body.maxZ;
      double ol = i == 0 ? obstacle.minX : i == 1 ? obstacle.minY : obstacle.minZ;
      double oh = i == 0 ? obstacle.maxX : i == 1 ? obstacle.maxY : obstacle.maxZ;
      double v = i == 0 ? delta.x : i == 1 ? delta.y : delta.z;
      if (Math.abs(v) < 1e-12) {
        if (hi <= ol || lo >= oh) return false;
      } else {
        double a = (ol - hi) / v, b = (oh - lo) / v;
        enter = Math.max(enter, Math.min(a, b));
        exit = Math.min(exit, Math.max(a, b));
        if (enter >= exit) return false;
      }
    }
    return enter < 1 && exit > 0;
  }

  public static boolean clear(Entity mover, Vec3 delta) {
    var body = mover.getBoundingBox();
    var area = body.expandTowards(delta).inflate(1e-5);
    for (var shape : mover.level().getBlockCollisions(mover, area))
      for (var box : shape.toAabbs()) if (hits(body, delta, box)) return false;
    for (var box : nearby(mover, area)) if (hits(body, delta, box)) return false;
    return true;
  }

  /** A stable local waypoint around a body, rather than repeatedly steering into its centre. */
  public static Vec3 detour(Entity mover, Vec3 goal) {
    return detour(mover, goal, p -> true);
  }

  public static Vec3 detour(
      Entity mover, Vec3 goal, java.util.function.Predicate<Vec3> admissible) {
    var body = mover.getBoundingBox();
    var delta = goal.subtract(mover.position());
    double reach = Math.min(2, delta.length());
    var ahead = delta.normalize().scale(reach);
    var bodies = nearby(mover, body.expandTowards(ahead).inflate(.2));
    Vec3 best = null;
    double score = Double.POSITIVE_INFINITY;
    for (var box : bodies) {
      if (!hits(body, ahead, box)) continue;
      double x0 = box.minX - (body.maxX - mover.getX()) - .12,
          x1 = box.maxX + (mover.getX() - body.minX) + .12,
          z0 = box.minZ - (body.maxZ - mover.getZ()) - .12,
          z1 = box.maxZ + (mover.getZ() - body.minZ) + .12;
      if (OrganismPhysics.inWater(mover)) {
        for (double y :
            new double[] {
              box.maxY + (mover.getY() - body.minY) + .12,
              box.minY - (body.maxY - mover.getY()) - .12
            }) {
          var p = new Vec3(mover.getX(), y, mover.getZ());
          var d = p.subtract(mover.position());
          if (d.lengthSqr() > .01
              && d.lengthSqr() <= 16
              && EcosystemWater.water(mover.level(), p)
              && admissible.test(p)
              && clear(mover, d)) {
            double cost = d.length() + p.distanceTo(goal);
            if (cost < score) {
              score = cost;
              best = p;
            }
          }
        }
      }
      for (double x : new double[] {x0, x1})
        for (double z : new double[] {z0, z1}) {
          var p = new Vec3(x, mover.getY(), z);
          var d = p.subtract(mover.position());
          if (d.lengthSqr() < .01 || !clear(mover, d) || !admissible.test(p)) continue;
          double s = d.length() + p.distanceTo(goal);
          if (s < score) {
            score = s;
            best = p;
          }
        }
    }
    return best;
  }
}
