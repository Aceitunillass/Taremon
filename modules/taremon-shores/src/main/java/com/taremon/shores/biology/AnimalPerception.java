package com.taremon.shores.biology;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

/** Local eyesight, not an ecosystem census. Peripheral cone spans 220 degrees. */
public final class AnimalPerception {
  private AnimalPerception() {}

  public static boolean inCone(Vec3 facing, Vec3 offset, double range) {
    double d = offset.length();
    return d <= range
        && (d < .001
            || facing.normalize().dot(offset.scale(1 / d)) >= Math.cos(Math.toRadians(110)));
  }

  public static boolean sees(Mob observer, Entity target, double range) {
    return !(target instanceof com.taremon.shores.fauna.ForagingBody h && h.fullyBuried())
        && !(target instanceof com.taremon.shores.entity.ArticulatedBody c
            && !(observer instanceof com.taremon.shores.entity.ArticulatedBody mate
                && mate.morph().guild == com.taremon.shores.ecology.ShoreGuilds.GASTROPOD)
            && c.seaSlugCamouflaged())
        && target.isAlive()
        && inCone(
            observer.getViewVector(1),
            target.getEyePosition().subtract(observer.getEyePosition()),
            range)
        && observer.hasLineOfSight(target);
  }

  public static boolean seesPoint(Mob observer, Vec3 target, double range) {
    return inCone(observer.getViewVector(1), target.subtract(observer.getEyePosition()), range)
        && observer
                .level()
                .clip(
                    new ClipContext(
                        observer.getEyePosition(),
                        target,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        observer))
                .getType()
            == net.minecraft.world.phys.HitResult.Type.MISS;
  }
}
