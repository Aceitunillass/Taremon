package com.taremon.shores.biology;

import java.util.*;

/** Shared production/offscreen face builder. Removes hidden faces and applies Minecraft-like face light. */
public final class BiologyMesh {
  public record Pixel(int group, float x, float y, float z, int color, boolean leaf) {}

  @FunctionalInterface
  public interface Face {
    void emit(int group, int color, float[] xyz);
  }

  private record Position(int x, int y, int z) {}

  private static final int STEP =
      4096; // exact 1/16 in a fixed point grid; preserves subpixel model origins.

  private static Position at(Pixel p) {
    return new Position(Math.round(p.x * 65536), Math.round(p.y * 65536), Math.round(p.z * 65536));
  }

  private static final int[][] DIRECTIONS = {
    {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}
  };
  private static final int[][][] CORNERS = {
    {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
    {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
    {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
    {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
    {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
    {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}
  };
  private static final double[] LIGHT = {.82, .90, .67, 1, .86, .95};

  private BiologyMesh() {}

  public static void build(List<Pixel> pixels, Face out) {
    var occupied = new HashSet<Position>();
    for (var p : pixels) if (!p.leaf && (p.color >>> 24) > 0) occupied.add(at(p));
    for (var p : pixels) {
      if ((p.color >>> 24) == 0) continue;
      var origin = at(p);
      for (int face = 0; face < 6; face++) {
        if (p.leaf && face != 5) continue;
        int[] d = DIRECTIONS[face];
        if (!p.leaf
            && occupied.contains(
                new Position(
                    origin.x + d[0] * STEP, origin.y + d[1] * STEP, origin.z + d[2] * STEP)))
          continue;
        int color = p.color & 0xff000000;
        for (int shift : new int[] {16, 8, 0})
          color |= (int) Math.round((p.color >> shift & 255) * LIGHT[face]) << shift;
        float[] xyz = new float[12];
        for (int n = 0; n < 4; n++) {
          xyz[n * 3] = p.x + CORNERS[face][n][0] * BiologyVisuals.PIXEL;
          xyz[n * 3 + 1] = p.y + CORNERS[face][n][1] * BiologyVisuals.PIXEL;
          xyz[n * 3 + 2] = p.z + (p.leaf ? 0 : CORNERS[face][n][2] * BiologyVisuals.PIXEL);
        }
        out.emit(p.group, color, xyz);
      }
    }
  }
}
