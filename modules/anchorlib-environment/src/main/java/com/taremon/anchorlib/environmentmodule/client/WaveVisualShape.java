package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.core.BlockPos;

/** Presentation only; never changes tide/flow simulation or writes water blocks. */
public final class WaveVisualShape {
  public static double washTop(double base, double shown, double floor) {
    return floor + BlockyWaveGeometry.layer(base + shown - floor);
  }

  public static boolean foamStep(double floor, double top, int exposedFaces) {
    return exposedFaces != 0 && Math.abs(top - floor - WaveWashMotion.PIXEL) < 1e-6;
  }

  public static double foamBottom(double low, double top) {
    return Math.max(low, top - WaveWashMotion.PIXEL);
  }

  public static double washFloor(double base, int blockY, boolean solid) {
    return solid ? Math.max(base, blockY + 1) : base;
  }

  public static double edgeWeight(WaveAnchorBounds bounds, int x, int z) {
    var p = new BlockPos(x, bounds.y(), z);
    if (!bounds.contains(p)) return 0;
    double distance = 3;
    for (int d = 1; d <= 3; d++)
      for (int dx = -1; dx <= 1; dx++)
        for (int dz = -1; dz <= 1; dz++)
          if ((dx != 0 || dz != 0) && !bounds.contains(p.offset(dx * d, 0, dz * d)))
            distance = Math.min(distance, d - .5);
    double t = distance / 3;
    return t * t * (3 - 2 * t);
  }

  private WaveVisualShape() {}
}
