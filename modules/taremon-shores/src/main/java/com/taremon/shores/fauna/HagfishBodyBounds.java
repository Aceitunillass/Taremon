package com.taremon.shores.fauna;

import net.minecraft.world.phys.*;

/** Native narrow worm body, rather than a length-by-length square collision prism. */
public final class HagfishBodyBounds {
  public static AABB at(Vec3 p, boolean baby, float yaw) {
    return at(p, baby, yaw, false);
  }

  public static AABB at(Vec3 p, boolean baby, float yaw, boolean deep) {
    double x = deep ? (baby ? 1.5 / 16. : 2.5 / 16.) : baby ? 1 / 16. : 2 / 16.,
        z = deep ? (baby ? 11 / 16. : 41 / 16.) : baby ? 9 / 16. : 25 / 16.,
        a = Math.toRadians(yaw),
        c = Math.abs(Math.cos(a)),
        s = Math.abs(Math.sin(a));
    double X = x * c + z * s, Z = x * s + z * c;
    return new AABB(p.x - X, p.y, p.z - Z, p.x + X, p.y + (baby ? 2 : deep ? 4 : 3) / 16., p.z + Z);
  }

  private HagfishBodyBounds() {}
}
