package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.taremon.anchorlib.environmentmodule.sky.WaveSideUv;

/** Exact original quad winding/UV arithmetic; shared by native parity tests. */
public final class WaveGeometryEmitter {
  public record Origin(double x, double y, double z) {}

  public static void foamTop(
      VertexConsumer out,
      WaveGeometryEmitter.Origin s,
      WaveSprite t,
      double x,
      double y,
      double z,
      float r,
      float g,
      float b,
      float a,
      int light,
      double time,
      boolean shader) {
    if (shader) {
      quad(out, s, t, x, y, z, x + 1, y, z, x + 1, y, z + 1, x, y, z + 1, r, g, b, a, light | 256);
      return;
    }
    for (int ix = 0; ix < 16; ix++)
      for (int iz = 0; iz < 16; iz++) {
        float[] c = ShoreFoam.color(r, g, b, (int) x * 16 + ix, (int) z * 16 + iz, time);
        float u = t.getU0() + (t.getU1() - t.getU0()) * ix / 16f,
            U = t.getU0() + (t.getU1() - t.getU0()) * (ix + 1) / 16f,
            v = t.getV0() + (t.getV1() - t.getV0()) * iz / 16f,
            V = t.getV0() + (t.getV1() - t.getV0()) * (iz + 1) / 16f;
        double X = x + ix / 16., Z = z + iz / 16., d = 1. / 16;
        vertex(out, s, X, y, Z, u, v, c[0], c[1], c[2], a, light);
        vertex(out, s, X + d, y, Z, U, v, c[0], c[1], c[2], a, light);
        vertex(out, s, X + d, y, Z + d, U, V, c[0], c[1], c[2], a, light);
        vertex(out, s, X, y, Z + d, u, V, c[0], c[1], c[2], a, light);
      }
  }

  public static void wallRect(
      VertexConsumer out,
      WaveGeometryEmitter.Origin s,
      WaveSprite t,
      double x,
      double X,
      double z,
      double Z,
      int side,
      double low,
      double high,
      float r,
      float g,
      float b,
      float a,
      int light) {
    if (high <= low) return;
    boolean flowing = t.flowing();
    for (double bottom = low; bottom < high - 1e-7; ) {
      double top = Math.min(high, Math.floor(bottom + 1e-7) + 1);
      float u = t.getU0(),
          U = t.getU((float) WaveSideUv.width(flowing)),
          v = t.getV((float) WaveSideUv.height(Math.floor(bottom + 1e-7) + 1 - top, flowing)),
          V = t.getV((float) WaveSideUv.height(Math.floor(bottom + 1e-7) + 1 - bottom, flowing));
      double ax = side == 1 || side == 3 ? X : x,
          az = side == 1 || side == 2 ? Z : z,
          bx = side == 0 || side == 3 ? X : x,
          bz = side == 0 || side == 2 ? z : Z;
      if (side < 2) {
        az += side == 0 ? .001 : -.001;
        bz = az;
      } else {
        ax += side == 2 ? .001 : -.001;
        bx = ax;
      }
      vertex(out, s, ax, bottom, az, u, V, r, g, b, a, light);
      vertex(out, s, bx, bottom, bz, U, V, r, g, b, a, light);
      vertex(out, s, bx, top, bz, U, v, r, g, b, a, light);
      vertex(out, s, ax, top, az, u, v, r, g, b, a, light);
      bottom = top;
    }
  }

  /** Only the missing strip above vanilla's sloping side edge; never redraw the vanilla water wall. */
  public static void surfaceJoin(
      VertexConsumer out,
      Origin origin,
      WaveSprite flow,
      double x,
      double z,
      int face,
      double first,
      double second,
      double top,
      float r,
      float g,
      float b,
      float alpha,
      int light) {
    first = Math.min(first, top);
    second = Math.min(second, top);
    if (top - Math.min(first, second) < 1e-7) return;
    float shade = face < 2 ? .8f : .6f;
    double ax = face == 1 || face == 3 ? x + 1 : x,
        az = face == 1 || face == 2 ? z + 1 : z,
        bx = face == 0 || face == 3 ? x + 1 : x,
        bz = face == 0 || face == 2 ? z : z + 1;
    float u = flow.getU0(),
        U =
            flow.getU(
                (float)
                    com.taremon.anchorlib.environmentmodule.sky.WaveSideUv.width(flow.flowing())),
        v = flow.getV0(),
        a =
            flow.getV(
                (float)
                    com.taremon.anchorlib.environmentmodule.sky.WaveSideUv.height(
                        top - first, flow.flowing())),
        B =
            flow.getV(
                (float)
                    com.taremon.anchorlib.environmentmodule.sky.WaveSideUv.height(
                        top - second, flow.flowing()));
    vertex(out, origin, ax, first, az, u, a, r * shade, g * shade, b * shade, alpha, light);
    vertex(out, origin, bx, second, bz, U, B, r * shade, g * shade, b * shade, alpha, light);
    vertex(out, origin, bx, top, bz, U, v, r * shade, g * shade, b * shade, alpha, light);
    vertex(out, origin, ax, top, az, u, v, r * shade, g * shade, b * shade, alpha, light);
  }

  public static void waterWall(
      VertexConsumer out,
      Origin origin,
      WaveSprite still,
      WaveSprite flow,
      double x,
      double z,
      int face,
      double low,
      double top,
      float r,
      float g,
      float b,
      float alpha,
      int light,
      boolean foam,
      double time,
      boolean shader) {
    waterWallRange(
        out, origin, still, flow, x, z, face, low, top, top, r, g, b, alpha, light, foam, time,
        shader);
  }

  /** A clipped side interval keeps the foam band anchored to the actual water surface. */
  public static void waterWallRange(
      VertexConsumer out,
      Origin origin,
      WaveSprite still,
      WaveSprite flow,
      double x,
      double z,
      int face,
      double low,
      double top,
      double surfaceTop,
      float r,
      float g,
      float b,
      float alpha,
      int light,
      boolean foam,
      double time,
      boolean shader) {
    double band = foam ? Math.max(low, Math.min(top, surfaceTop - WaveWashMotion.PIXEL)) : top;
    float shade = face < 2 ? .8f : .6f;
    if (band > low)
      wallRect(
          out, origin, flow, x, x + 1, z, z + 1, face, low, band, r * shade, g * shade, b * shade,
          alpha, light);
    if (foam && top > band) {
      float[] color =
          shader
              ? new float[] {r, g, b}
              : ShoreFoam.color(r, g, b, (int) x * 16, (int) z * 16, time);
      wallRect(
          out,
          origin,
          still,
          x,
          x + 1,
          z,
          z + 1,
          face,
          band,
          top,
          color[0] * shade,
          color[1] * shade,
          color[2] * shade,
          alpha,
          shader ? light | 512 | face << 10 : light);
    }
  }

  public static void vertex(
      VertexConsumer out,
      WaveGeometryEmitter.Origin s,
      double x,
      double y,
      double z,
      float u,
      float v,
      float r,
      float g,
      float b,
      float a,
      int light) {
    out.addVertex((float) (x - s.x()), (float) (y - s.y()), (float) (z - s.z()))
        .setColor(r, g, b, a)
        .setUv(u, v)
        .setLight(light);
  }

  public static void quad(
      VertexConsumer b,
      WaveGeometryEmitter.Origin s,
      WaveSprite t,
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      double u,
      double w,
      double v,
      double U,
      double W,
      double V,
      float red,
      float green,
      float blue,
      float alpha,
      int light) {
    vertex(b, s, x, y, z, t.getU0(), t.getV0(), red, green, blue, alpha, light);
    vertex(b, s, X, Y, Z, t.getU1(), t.getV0(), red, green, blue, alpha, light);
    vertex(b, s, u, w, v, t.getU1(), t.getV1(), red, green, blue, alpha, light);
    vertex(b, s, U, W, V, t.getU0(), t.getV1(), red, green, blue, alpha, light);
  }

  private WaveGeometryEmitter() {}
}
