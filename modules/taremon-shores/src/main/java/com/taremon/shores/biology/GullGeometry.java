package com.taremon.shores.biology;

import java.util.*;

/** Native cushion dimensions (16 x 4 x 16); eggs remain real 1/16 pixels. */
public final class GullGeometry {
  public record Pixel(int x, int y, int z, int rgb, String part, int planeAxis) {
    public Pixel(int x, int y, int z, int rgb, String part) {
      this(x, y, z, rgb, part, -1);
    }
  }

  public record Surface(float[] xyz, float[] uv) {}

  public static List<Surface> cushion() {
    float x = -8 + .005f, X = 8 - .005f, y = .005f, Y = 4 - .005f, z = -8 + .005f, Z = 8 - .005f;
    float[][] faces = {
      {X, Y, z, x, Y, z, x, y, z, X, y, z},
      {x, Y, Z, X, Y, Z, X, y, Z, x, y, Z},
      {x, Y, z, x, Y, Z, x, y, Z, x, y, z},
      {X, Y, Z, X, Y, z, X, y, z, X, y, Z},
      {x, y, z, X, y, z, X, y, Z, x, y, Z},
      {x, Y, Z, X, Y, Z, X, Y, z, x, Y, z}
    };
    var out = new ArrayList<Surface>();
    for (int i = 0; i < faces.length; i++) {
      float[] q = faces[i].clone();
      for (int j = 0; j < q.length; j++) q[j] /= 16;
      out.add(new Surface(q, new float[] {0, 0, 1, 0, 1, i < 4 ? .25f : 1, 0, i < 4 ? .25f : 1}));
    }
    return List.copyOf(out);
  }

  public static List<Pixel> nest(int eggs) {
    var p = new ArrayList<Pixel>();
    for (int i = 0; i < Math.min(2, eggs); i++) {
      int cx = eggs == 1 ? 0 : i == 0 ? -4 : 4;
      for (int x = -2; x <= 2; x++)
        for (int z = -2; z <= 2; z++)
          for (int y = 4; y < 10; y++) {
            if ((y == 4 || y == 9) && (Math.abs(x) > 1 || Math.abs(z) > 1)) continue;
            if (Math.abs(x) == 2 && Math.abs(z) == 2) continue;
            int c =
                Math.floorMod(x * 13 + z * 7 + y * 3 + i * 11, 11) < 2
                    ? 0x92856F
                    : Math.floorMod(x + y + z, 3) == 0 ? 0xD9CDB0 : 0xECE2C7;
            p.add(new Pixel(cx + x, y, z, c, "egg"));
          }
    }
    return List.copyOf(p);
  }
}
