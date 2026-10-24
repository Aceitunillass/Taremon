package com.taremon.shores.biology;

/** Native-pixel fronds shared by the renderer and collision/clearance geometry. */
public final class ReferenceAlgalGeometry040 {
  public static void emit(BiologyNetwork.Individual o, BiologyVisuals.Quad out) {
    var morph = AlgalMorph.values()[o.algalMorph()];
    int phase = Math.floorMod((int) o.seed(), 255) - 127;
    var motion = new BiologyVisuals.Motion(1 + o.face(), phase, 0, o.x(), o.y(), o.z());
    int height = 12 + Math.floorMod((int) o.seed(), 5);
    for (int plane = 0; plane < 2; plane++)
      for (int y = 0; y < height; y++)
        for (int x = -5; x <= 5; x++) {
          boolean pixel =
              morph == AlgalMorph.FUCUS
                  ? x == 0
                      || y >= 3
                          && (Math.abs(x) == 1 + (y / 3) % 4 && y % 3 != 0
                              || Math.abs(x) <= ((y / 4) % 3 + 1) && y % 4 == 0)
                  : y < 3
                      ? x == 0
                      : Math.abs(x) <= Math.min(5, 1 + (height - y) / 2)
                          && !(Math.abs(x) > 2 && y % 4 == 1);
          if (!pixel) continue;
          int rgb = morph.color(o.condition(), o.phenotype());
          rgb =
              BiologyVisuals.lerp(
                  rgb,
                  (x + y + o.phenotype()) % 4 == 0 ? 0xD4B18A : 0x482B3E,
                  .08 + .12 * (1 - y / (double) height));
          float X = x / 16f, Y = y / 16f;
          float[] vertices =
              plane == 0
                  ? new float[] {
                    X, Y, 0, X + 1 / 16f, Y, 0, X + 1 / 16f, Y + 1 / 16f, 0, X, Y + 1 / 16f, 0
                  }
                  : new float[] {
                    0, Y, X, 0, Y, X + 1 / 16f, 0, Y + 1 / 16f, X + 1 / 16f, 0, Y + 1 / 16f, X
                  };
          float[] uv = {0, 1 / 16f, 1 / 16f, 1 / 16f, 1 / 16f, 0, 0, 0};
          float[] positioned = BiologyVisuals.orient(vertices, o.face(), o.x(), o.y(), o.z());
          out.emit(0, 0xFF000000 | rgb, "white", motion, positioned, uv);
          float[] reversed = new float[12];
          for (int i = 0; i < 4; i++) System.arraycopy(positioned, (3 - i) * 3, reversed, i * 3, 3);
          out.emit(0, 0xFF000000 | rgb, "white", motion, reversed, uv);
        }
  }

  private ReferenceAlgalGeometry040() {}
}
