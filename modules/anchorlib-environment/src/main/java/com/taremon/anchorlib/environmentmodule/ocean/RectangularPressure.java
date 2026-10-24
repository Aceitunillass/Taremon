package com.taremon.anchorlib.environmentmodule.ocean;

import com.taremon.anchorlib.environment.*;

/** Exact separable Neumann inversion of the same pressure matrix, only when every internal face has equal area.
 * Irregular geometry falls back to PCG. No different flow equations, cadence, resolution or tracer scheme.
 */
final class RectangularPressure {
  private record Basis(int n, double[] c, double[] lambda) {}

  private static final java.util.Map<Integer, Basis> BASES =
      new java.util.concurrent.ConcurrentHashMap<>();

  private static Basis basis(int n) {
    return BASES.computeIfAbsent(
        n,
        N -> {
          double[] c = new double[N * N], l = new double[N];
          for (int k = 0; k < N; k++) {
            l[k] = 2 - 2 * Math.cos(Math.PI * k / N);
            for (int j = 0; j < N; j++)
              c[k * N + j] =
                  Math.sqrt((k == 0 ? 1. : 2.) / N) * Math.cos(Math.PI * (j + .5) * k / N);
          }
          return new Basis(N, c, l);
        });
  }

  private final AnchorGeometry geometry;
  private final double[] a, b;
  private final int[] indices;

  RectangularPressure(AnchorGeometry g) {
    geometry = g;
    a = new double[g.cellCount()];
    b = new double[g.cellCount()];
    indices = new int[g.cellCount()];
  }

  boolean solve(
      int[] active, int count, boolean[] valid, double[] area, double[] rhs, double[] pressure) {
    if (count == 0) return false;
    int minX = 99, minY = 99, minZ = 99, maxX = -99, maxY = -99, maxZ = -99;
    for (int n = 0; n < count; n++) {
      long k = geometry.keyAtIndex(active[n]);
      int x = CellKey3D.x(k), y = CellKey3D.y(k), z = CellKey3D.z(k);
      minX = Math.min(minX, x);
      maxX = Math.max(maxX, x);
      minY = Math.min(minY, y);
      maxY = Math.max(maxY, y);
      minZ = Math.min(minZ, z);
      maxZ = Math.max(maxZ, z);
    }
    int nx = maxX - minX + 1, ny = maxY - minY + 1, nz = maxZ - minZ + 1;
    if (nx * ny * nz != count) return false;
    double weight = 0;
    for (int n = 0; n < count; n++) {
      int i = active[n];
      long k = geometry.keyAtIndex(i);
      int x = CellKey3D.x(k), y = CellKey3D.y(k), z = CellKey3D.z(k);
      for (int axis = 0; axis < 3; axis++) {
        boolean internal = axis == 0 ? x < maxX : axis == 1 ? y < maxY : z < maxZ;
        if (internal) {
          double w = area[i * 3 + axis];
          if (w <= 0) return false;
          if (weight == 0) weight = w;
          else if (weight != w) return false;
        }
      }
    }
    if (weight == 0) {
      pressure[active[0]] = 0;
      return true;
    }
    int cursor = 0;
    for (int y = minY; y <= maxY; y++)
      for (int x = minX; x <= maxX; x++)
        for (int z = minZ; z <= maxZ; z++) {
          int i = geometry.index(CellKey3D.pack(x, y, z));
          if (i < 0 || !valid[i]) return false;
          indices[cursor] = i;
          a[cursor++] = rhs[i];
        }
    var X = basis(nx);
    var Y = basis(ny);
    var Z = basis(nz);
    transform(a, b, nx, ny, nz, 0, X, false);
    transform(b, a, nx, ny, nz, 1, Y, false);
    transform(a, b, nx, ny, nz, 2, Z, false);
    for (int y = 0; y < ny; y++)
      for (int x = 0; x < nx; x++)
        for (int z = 0; z < nz; z++) {
          int i = (y * nx + x) * nz + z;
          double eigen = weight * (X.lambda[x] + Y.lambda[y] + Z.lambda[z]);
          a[i] = eigen > 0 ? b[i] / eigen : 0;
        }
    transform(a, b, nx, ny, nz, 2, Z, true);
    transform(b, a, nx, ny, nz, 1, Y, true);
    transform(a, b, nx, ny, nz, 0, X, true);
    for (int i = 0; i < count; i++) pressure[indices[i]] = b[i];
    return true;
  }

  private static void transform(
      double[] in, double[] out, int nx, int ny, int nz, int axis, Basis basis, boolean inverse) {
    int n = basis.n;
    for (int y = 0; y < ny; y++)
      for (int x = 0; x < nx; x++)
        for (int z = 0; z < nz; z++) {
          int k = axis == 0 ? x : axis == 1 ? y : z;
          double sum = 0;
          for (int j = 0; j < n; j++) {
            int i =
                axis == 0
                    ? (y * nx + j) * nz + z
                    : axis == 1 ? (j * nx + x) * nz + z : (y * nx + x) * nz + j;
            sum += in[i] * basis.c[(inverse ? j * n + k : k * n + j)];
          }
          out[(y * nx + x) * nz + z] = sum;
        }
  }
}
