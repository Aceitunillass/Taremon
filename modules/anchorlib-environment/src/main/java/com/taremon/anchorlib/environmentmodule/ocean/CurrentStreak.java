package com.taremon.anchorlib.environmentmodule.ocean;

/** Pure geometry shared by the production renderer and offscreen/unit fixtures. */
public final class CurrentStreak {
  private CurrentStreak() {}

  public static boolean quad(
      float[] out,
      double x,
      double y,
      double z,
      double vx,
      double vy,
      double vz,
      double eyeX,
      double eyeY,
      double eyeZ) {
    double m = Math.sqrt(vx * vx + vy * vy + vz * vz);
    if (m < 1e-6) return false;
    double dx = vx / m, dy = vy / m, dz = vz / m;
    double ex = eyeX - x, ey = eyeY - y, ez = eyeZ - z;
    double sx = dy * ez - dz * ey, sy = dz * ex - dx * ez, sz = dx * ey - dy * ex;
    double w = Math.sqrt(sx * sx + sy * sy + sz * sz);
    if (w < 1e-8) {
      sx = dz;
      sy = 0;
      sz = -dx;
      w = Math.hypot(sx, sz);
      if (w < 1e-8) {
        sx = 1;
        w = 1;
      }
    }
    sx *= .025 / w;
    sy *= .025 / w;
    sz *= .025 / w;
    double length = Math.min(.5, .12 + 10 * m);
    put(out, 0, x + sx, y + sy, z + sz);
    put(out, 3, x - sx, y - sy, z - sz);
    put(out, 6, x - dx * length - sx, y - dy * length - sy, z - dz * length - sz);
    put(out, 9, x - dx * length + sx, y - dy * length + sy, z - dz * length + sz);
    return true;
  }

  private static void put(float[] out, int i, double x, double y, double z) {
    out[i] = (float) x;
    out[i + 1] = (float) y;
    out[i + 2] = (float) z;
  }
}
