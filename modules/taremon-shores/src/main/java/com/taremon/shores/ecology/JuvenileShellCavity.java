package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** A three-by-two-by-three world-pixel abdomen must fit and have a clear horizontal entry. */
public final class JuvenileShellCavity {
  public record Cavity(double x, double y, double z, int entryX, int entryZ) {}

  private static final Map<String, Optional<Cavity>> CACHE = new HashMap<>();

  private JuvenileShellCavity() {}

  public static Optional<Cavity> cavity(String kind) {
    return CACHE.computeIfAbsent(kind, k -> find(ShellGeometry.voxels(k)));
  }

  public static boolean fits(String kind) {
    return cavity(kind).isPresent();
  }

  private record Pixel(int x, int y, int z) {}

  public static boolean fits(List<ShellGeometry.Voxel> geometry) {
    return find(geometry).isPresent();
  }

  public static Optional<Cavity> find(List<ShellGeometry.Voxel> geometry) {
    if (geometry.isEmpty()) return Optional.empty();
    var solid = new HashSet<Pixel>();
    int loX = 999, loY = 999, loZ = 999, hiX = -999, hiY = -999, hiZ = -999;
    for (var v : geometry) {
      if (v.pearl()) continue;
      int x = (int) Math.floor(v.x() * 16),
          y = (int) Math.floor(v.y() * 16),
          z = (int) Math.floor(v.z() * 16);
      solid.add(new Pixel(x, y, z));
      loX = Math.min(loX, x);
      loY = Math.min(loY, y);
      loZ = Math.min(loZ, z);
      hiX = Math.max(hiX, x);
      hiY = Math.max(hiY, y);
      hiZ = Math.max(hiZ, z);
    }
    int cx = (loX + hiX) / 2, cz = (loZ + hiZ) / 2;
    for (int x = cx - 2; x <= cx + 2; x++)
      for (int z = cz - 2; z <= cz + 2; z++)
        for (int y = loY + 1; y <= Math.min(hiY - 1, loY + 8); y++) {
          if (x < loX + 1 || x + 2 >= hiX || z < loZ + 1 || z + 2 >= hiZ || !clear(solid, x, y, z))
            continue;
          int shield = 0;
          for (var v : solid)
            if (v.x >= x - 1
                && v.x <= x + 3
                && v.y >= y - 1
                && v.y <= y + 2
                && v.z >= z - 1
                && v.z <= z + 3) shield++;
          if (shield < 12) continue;
          for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            boolean entry = true;
            for (int n = 1; n <= Math.max(hiX - loX, hiZ - loZ) + 3; n++) {
              int X = x + d[0] * n, Z = z + d[1] * n;
              if (!clear(solid, X, y, Z)) {
                entry = false;
                break;
              }
              if (X > hiX || X + 2 < loX || Z > hiZ || Z + 2 < loZ) break;
            }
            if (entry)
              return Optional.of(new Cavity((x + 1.5) / 16., y / 16., (z + 1.5) / 16., d[0], d[1]));
          }
        }
    return Optional.empty();
  }

  private static boolean clear(Set<Pixel> solid, int x, int y, int z) {
    for (int X = x; X < x + 3; X++)
      for (int Y = y; Y < y + 2; Y++)
        for (int Z = z; Z < z + 3; Z++) if (solid.contains(new Pixel(X, Y, Z))) return false;
    return true;
  }
}
