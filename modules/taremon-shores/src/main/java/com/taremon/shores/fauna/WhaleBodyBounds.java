package com.taremon.shores.fauna;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Broad phase of the native flesh volumes; excludes fins and empty space beyond the tail. */
public final class WhaleBodyBounds {
  private WhaleBodyBounds() {}

  public static AABB at(Vec3 origin, boolean baby, float yaw) {
    double halfWidth = (baby ? 8 : 16) / 16.,
        front = (baby ? -28 : -56) / 16.,
        rear = (baby ? 22 : 44) / 16.,
        height = (baby ? 16 : 32) / 16.;
    double angle = Math.toRadians(180 - yaw),
        c = Math.cos(angle),
        s = Math.sin(angle),
        minX = Double.POSITIVE_INFINITY,
        minZ = minX,
        maxX = Double.NEGATIVE_INFINITY,
        maxZ = maxX;
    for (double x : new double[] {-halfWidth, halfWidth})
      for (double z : new double[] {front, rear}) {
        double X = x * c + z * s, Z = z * c - x * s;
        minX = Math.min(minX, X);
        maxX = Math.max(maxX, X);
        minZ = Math.min(minZ, Z);
        maxZ = Math.max(maxZ, Z);
      }
    return new AABB(
        origin.x + minX,
        origin.y,
        origin.z + minZ,
        origin.x + maxX,
        origin.y + height,
        origin.z + maxZ);
  }
}
