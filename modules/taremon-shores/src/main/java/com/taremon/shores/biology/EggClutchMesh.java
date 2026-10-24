package com.taremon.shores.biology;

import java.util.*;

/** Native 1/16-block eggs, with membrane, raised yolk and exposed faces only. */
public final class EggClutchMesh {
  public record Face(float[] xyz, float[] uv, int color) {}

  private record Pos(int x, int y, int z) {}

  private static final int[][] NORMALS = {
    {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}
  };

  private EggClutchMesh() {}

  public static List<Face> faces(int kind, int count, int phase, long seed, boolean carried) {
    if (count <= 0) return List.of();
    count = Math.min(24, count);
    phase = Math.max(0, Math.min(3, phase));
    var cells = new LinkedHashMap<Pos, Integer>();
    var random = new Random(seed ^ ((long) kind * 0x9E3779B9L));
    int diameter = carried ? 2 : 3,
        cols = Math.min(carried ? 3 : 4, count),
        rows = (count + cols - 1) / cols,
        stride = diameter + (carried ? 0 : 1);
    for (int egg = 0; egg < count; egg++) {
      int cx = (egg % cols) * stride - (cols * stride - 1) / 2,
          cz = (egg / cols) * stride - (rows * stride - 1) / 2;
      boolean developing = phase >= 2 && random.nextBoolean();
      if (kind == 8) { // Preserve the distinctive, hooked hagfish capsule silhouette.
        if (egg >= 4) break;
        for (int y = 0; y < 2; y++)
          for (int z = -2; z <= 2; z++)
            for (int x = -1; x <= 1; x++)
              if (!(Math.abs(z) == 2 && Math.abs(x) == 1))
                cells.put(new Pos(egg * 4 + x - 2, y, z), y == 0 ? 0 : 2);
        continue;
      }
      for (int z = 0; z < diameter; z++)
        for (int x = 0; x < diameter; x++) {
          int role = (x == 1 && z == 1) ? (developing ? 4 : 2) : ((x + z + egg) % 3 == 0 ? 0 : 1);
          cells.put(new Pos(cx + x, 0, cz + z), role);
        }
      // A native raised cap makes both carried and attached eggs genuinely 3D.
      if (carried) cells.put(new Pos(cx + 1, 1, cz + 1), developing ? 4 : 3);
      else
        for (int z = 0; z < 3; z++)
          for (int x = 0; x < 3; x++)
            if (x == 1 || z == 1)
              cells.put(new Pos(cx + x, 1, cz + z), x == 1 && z == 1 ? (developing ? 4 : 3) : 2);
    }
    var out = new ArrayList<Face>();
    for (var entry : cells.entrySet()) {
      var p = entry.getKey();
      float x = p.x / 16f,
          y = p.y / 16f,
          z = p.z / 16f,
          X = x + 1f / 16,
          Y = y + 1f / 16,
          Z = z + 1f / 16;
      float[][] q = {
        {X, Y, z, x, Y, z, x, y, z, X, y, z},
        {x, Y, Z, X, Y, Z, X, y, Z, x, y, Z},
        {x, Y, z, x, Y, Z, x, y, Z, x, y, z},
        {X, Y, Z, X, Y, z, X, y, z, X, y, Z},
        {x, y, z, X, y, z, X, y, Z, x, y, Z},
        {x, Y, Z, X, Y, Z, X, Y, z, x, Y, z}
      };
      for (int f = 0; f < 6; f++) {
        int[] n = NORMALS[f];
        if (cells.containsKey(new Pos(p.x + n[0], p.y + n[1], p.z + n[2]))) continue;
        int role = f == 4 ? 5 : entry.getValue();
        // Directional pigment lights and shadows, one atlas pixel per native face.
        int tone =
            f == 4
                ? 0
                : f == 5 ? (Math.floorMod(p.x - p.z, 3) == 0 ? 3 : 2) : (f == 0 || f == 2 ? 1 : 0);
        float u = role / 16f, v = (phase * 4 + tone) / 16f, d = 1f / 16;
        out.add(
            new Face(
                q[f],
                new float[] {u, v, u + d, v, u + d, v + d, u, v + d},
                f == 5 ? 0xFFFFFF : f == 4 ? 0x777777 : (f == 0 || f == 2 ? 0xE5E5E5 : 0xB8B8B8)));
      }
    }
    return List.copyOf(out);
  }
}
