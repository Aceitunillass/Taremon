package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;

/** Finite frontal entrainment during an open-mouth lunge, not a persistent Environmental Grid source.
 * Radius/speed are explicit Taremon design values; no claim of blue-whale suction physiology. */
public final class WhaleInflow {
  public static Vec3 motion(Vec3 mouth, Vec3 forward, Vec3 point, double radius, double dt) {
    if (!(dt > 0) || !(radius > 0)) return Vec3.ZERO;
    var offset = point.subtract(mouth);
    double d = offset.length();
    if (d < 1e-8 || d >= radius || offset.normalize().dot(forward) < -.12) return Vec3.ZERO;
    double velocity = .055 * Math.pow(1 - d / radius, 2);
    return offset.scale(-Math.min(d, velocity * dt) / d);
  }

  private WhaleInflow() {}
}
