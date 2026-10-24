package com.taremon.shores.biology;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Stop at a finite contact gap instead of routing through the target's collision volume. */
public final class BodyContactApproach {
  private BodyContactApproach() {}

  public static Vec3 offset(AABB body, AABB target, double gap) {
    var delta = target.getCenter().subtract(body.getCenter());
    double t = 0;
    double[] d = {delta.x, delta.y, delta.z},
        r = {(body.getXsize() + target.getXsize()) * .5,
             (body.getYsize() + target.getYsize()) * .5,
             (body.getZsize() + target.getZsize()) * .5};
    for (int i = 0; i < 3; i++)
      if (Math.abs(d[i]) > 1e-12)
        t = Math.max(t, (Math.abs(d[i]) - r[i] - Math.max(0, gap)) / Math.abs(d[i]));
    return delta.scale(Math.max(0, Math.min(1, t)));
  }

  public static Vec3 destination(Entity mover, Entity target) {
    return mover.position().add(offset(mover.getBoundingBox(), target.getBoundingBox(), .025));
  }
}
