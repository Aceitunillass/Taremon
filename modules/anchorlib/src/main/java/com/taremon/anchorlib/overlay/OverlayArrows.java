package com.taremon.anchorlib.overlay;

import com.taremon.anchorlib.environment.CellKey3D;

/** Cached cross-plane arrows aligned with real XYZ vectors; shader animates their shaft gaps. */
public final class OverlayArrows {
  @FunctionalInterface
  public interface Consumer {
    void quad(float[] xyz, int color, float[] uv);
  }

  public static int segments(double strength) {
    return 1 + (int) Math.round(Math.max(0, Math.min(1, strength)) * 8);
  }

  private static double[] cross(double[] a, double[] b) {
    return new double[] {
      a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]
    };
  }

  private static double[] normalized(double[] a) {
    double n = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    return new double[] {a[0] / n, a[1] / n, a[2] / n};
  }

  private static double[] point(
      double[] center, double[] direction, double along, double[] side, double offset) {
    return new double[] {
      center[0] + direction[0] * along + side[0] * offset,
      center[1] + direction[1] * along + side[1] * offset,
      center[2] + direction[2] * along + side[2] * offset
    };
  }

  private static void bar(
      double[] start,
      double[] end,
      double[] side,
      double width,
      int color,
      float u0,
      float u1,
      float strength,
      Consumer out) {
    float[] xyz = new float[12];
    for (int i = 0; i < 4; i++) {
      var p = i == 0 || i == 3 ? start : end;
      double sign = i < 2 ? -1 : 1;
      for (int axis = 0; axis < 3; axis++)
        xyz[i * 3 + axis] = (float) (p[axis] + side[axis] * width * sign);
    }
    out.quad(xyz, color, new float[] {u0, strength, u1, strength, u1, strength, u0, strength});
  }

  public static void visit(ClientOverlayCache cache, Consumer out) {
    if (cache.vectors() == null) return;
    for (int i = 0; i < cache.geometry().count(); i++)
      if (cache.vectors().available(i))
        cell(
            cache,
            i,
            0xdc000000
                | ((VectorMetric<?>) cache.registry().metric(cache.selection().metric()))
                        .gradient()
                        .color(cache.vectors().temperature(i))
                    & 0xffffff,
            2,
            (xyz, col, uv) -> out.quad(xyz.clone(), col, uv.clone()));
  }

  public static void cell(ClientOverlayCache cache, int i, int color, int quality, Consumer out) {
    var buffer = cache.vectors();
    var shape = cache.geometry();
    long key = shape.key(i);
    double x = CellKey3D.x(key) * (double) shape.cellSize(),
        y = CellKey3D.y(key) * (double) shape.cellSize(),
        z = CellKey3D.z(key) * (double) shape.cellSize();
    double fx = buffer.component(i, 0),
        fy = buffer.component(i, 1),
        fz = buffer.component(i, 2),
        strength = Math.sqrt(fx * fx + fy * fy + fz * fz);
    float[] xyz = new float[12], uv = new float[8];
    if (strength < 1. / 32767) {
      emit(x - .045, y, z, x + .045, y, z, 0, 1, 0, .045, color, -1, -1, 0, xyz, uv, out);
      emit(x - .045, y, z, x + .045, y, z, 0, 0, 1, .045, color, -1, -1, 0, xyz, uv, out);
      return;
    }
    double dx = fx / strength, dy = fy / strength, dz = fz / strength, sx, sy, sz;
    if (Math.abs(dy) < .9) {
      sx = -dz;
      sy = 0;
      sz = dx;
    } else {
      sx = 0;
      sy = dz;
      sz = -dy;
    }
    double n = Math.sqrt(sx * sx + sy * sy + sz * sz);
    sx /= n;
    sy /= n;
    sz /= n;
    double ox = dy * sz - dz * sy, oy = dz * sx - dx * sz, oz = dx * sy - dy * sx;
    float intensity = (float) Math.min(1, strength);
    for (int plane = 0; plane < 2; plane++) {
      double px = plane == 0 ? sx : ox, py = plane == 0 ? sy : oy, pz = plane == 0 ? sz : oz;
      emit(
          x - dx * .85,
          y - dy * .85,
          z - dz * .85,
          x + dx * .58,
          y + dy * .58,
          z + dz * .58,
          px,
          py,
          pz,
          .032,
          color,
          0,
          segments(strength),
          intensity,
          xyz,
          uv,
          out);
      if (quality == 1) {
        triangle(
            x + dx * .95,
            y + dy * .95,
            z + dz * .95,
            x + dx * .5,
            y + dy * .5,
            z + dz * .5,
            px,
            py,
            pz,
            color,
            intensity,
            xyz,
            uv,
            out);
      } else
        for (int sign = -1; sign <= 1; sign += 2)
          emit(
              x + dx * .95,
              y + dy * .95,
              z + dz * .95,
              x + dx * .5 + sign * .24 * px,
              y + dy * .5 + sign * .24 * py,
              z + dz * .5 + sign * .24 * pz,
              px,
              py,
              pz,
              .04,
              color,
              -1,
              -1,
              intensity,
              xyz,
              uv,
              out);
    }
  }

  private static void triangle(
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      double sx,
      double sy,
      double sz,
      int color,
      float strength,
      float[] xyz,
      float[] uv,
      Consumer out) {
    for (int i = 0; i < 4; i++) {
      boolean tip = i == 0 || i == 3;
      double sign = i == 1 ? -1 : 1;
      xyz[i * 3] = (float) (tip ? x : X + sign * sx * .24);
      xyz[i * 3 + 1] = (float) (tip ? y : Y + sign * sy * .24);
      xyz[i * 3 + 2] = (float) (tip ? z : Z + sign * sz * .24);
      uv[i * 2] = -1;
      uv[i * 2 + 1] = strength;
    }
    out.quad(xyz, color, uv);
  }

  /** Arrays are ephemeral scratch storage; a retaining consumer must copy them. */
  private static void emit(
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      double sx,
      double sy,
      double sz,
      double width,
      int color,
      float u0,
      float u1,
      float strength,
      float[] xyz,
      float[] uv,
      Consumer out) {
    for (int i = 0; i < 4; i++) {
      boolean start = i == 0 || i == 3;
      double sign = i < 2 ? -1 : 1;
      xyz[i * 3] = (float) ((start ? x : X) + sx * width * sign);
      xyz[i * 3 + 1] = (float) ((start ? y : Y) + sy * width * sign);
      xyz[i * 3 + 2] = (float) ((start ? z : Z) + sz * width * sign);
      uv[i * 2] = start ? u0 : u1;
      uv[i * 2 + 1] = strength;
    }
    out.quad(xyz, color, uv);
  }

  private OverlayArrows() {}
}
