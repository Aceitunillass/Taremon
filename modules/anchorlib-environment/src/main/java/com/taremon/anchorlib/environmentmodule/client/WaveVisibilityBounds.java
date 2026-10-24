package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.world.phys.AABB;

/** Conservative swept bounds: include current amplitude/tide, retained draining film and maximum shore reach. */
final class WaveVisibilityBounds {
  record Wet(double x, double y, double z, double X, double Y, double Z) {}

  static Wet wet(int[] xs, int[] zs, int[] masks, int[] waterY) {
    double x = Double.POSITIVE_INFINITY, z = x, y = x, X = Double.NEGATIVE_INFINITY, Z = X, Y = X;
    for (int tile = 0; tile < masks.length; tile++)
      if (masks[tile] != 0)
        for (int dx = -1; dx <= 1; dx++)
          for (int dz = -1; dz <= 1; dz++) {
            int bit = (dx + 1) * 3 + dz + 1;
            if ((masks[tile] & (1 << bit)) == 0) continue;
            int level = waterY[tile * 9 + bit];
            x = Math.min(x, xs[tile] + dx);
            X = Math.max(X, xs[tile] + dx + 1);
            z = Math.min(z, zs[tile] + dz);
            Z = Math.max(Z, zs[tile] + dz + 1);
            y = Math.min(y, level);
            Y = Math.max(Y, level + 1);
          }
    if (!Double.isFinite(x)) return null;
    return new Wet(x, y, z, X, Y, Z);
  }

  static Wet union(Wet a, Wet b) {
    if (a == null) return b;
    if (b == null) return a;
    return new Wet(
        Math.min(a.x, b.x),
        Math.min(a.y, b.y),
        Math.min(a.z, b.z),
        Math.max(a.X, b.X),
        Math.max(a.Y, b.Y),
        Math.max(a.Z, b.Z));
  }

  static AABB of(
      WaveAnchorBounds anchor, Wet wet, double tide, double amp, double fade, double retainedTop) {
    if (wet == null) return null;
    double x = wet.x, y = wet.y, z = wet.z, X = wet.X, Y = wet.Y, Z = wet.Z;
    double top = Math.max(retainedTop, Y + Math.max(0, (tide + Math.abs(amp)) * Math.abs(fade)));
    return new AABB(
        Math.max(anchor.x() + anchor.geometry().minBlock(), x - 16) - 1e-4,
        y - 1e-4,
        Math.max(anchor.z() + anchor.geometry().minBlock(), z - 16) - 1e-4,
        Math.min(anchor.x() + anchor.geometry().maxBlockExclusive(), X + 16) + 1e-4,
        Math.min(anchor.ceiling(), top) + 1e-4,
        Math.min(anchor.z() + anchor.geometry().maxBlockExclusive(), Z + 16) + 1e-4);
  }
}
