package com.taremon.anchorlib.environmentmodule.client;

/** Heights of the existing block/slab cloud footprint; absent corners expose adjacent walls. */
public final class CloudGeometry {
  private CloudGeometry() {}

  public static double height(int x, int z, int width, int depth, int variant) {
    if (x < 0 || z < 0 || x >= width || z >= depth || (x == width - 1 && z == depth - 1)) return 0;
    return (x + z + variant) % 3 == 0 ? 1 : .5;
  }

  public static double exposed(double own, double neighbor) {
    return Math.max(0, own - neighbor);
  }
}
