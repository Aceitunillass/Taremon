package com.taremon.anchorlib.environmentmodule.client;

/** Conservative fog bound: also valid for cylindrical fog; no terrain queries or temporary boxes. */
final class WaveDrawBounds {
  static boolean visible(
      double eyeX,
      double eyeY,
      double eyeZ,
      double x,
      double z,
      double floor,
      double top,
      double distance) {
    if (!Double.isFinite(distance) || distance >= 1024) return true;
    double dx = Math.max(Math.max(x - eyeX, eyeX - x - 1), 0),
        dz = Math.max(Math.max(z - eyeZ, eyeZ - z - 1), 0),
        dy = Math.max(Math.max(floor - eyeY, eyeY - top), 0);
    double limit = Math.max(0, distance) + 1;
    return dy <= limit && dx * dx + dz * dz <= limit * limit;
  }

  private WaveDrawBounds() {}
}
