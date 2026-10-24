package com.taremon.shores.biology;

/** Native planar polyps. Skeleton, biomass, solid bounds and attachment remain unchanged. */
public final class CoralExpressions {
  public static void emit(BiologyNetwork.Individual o, BiologyVisuals.Quad out) {
    if (o.kind() != 1 || o.biomass() <= 0) return;
    var units = CoralShape.units(o.seed());
    int n = Math.min(12, (int) Math.ceil(o.biomass()));
    for (int i = 0; i < n; i++) {
      var u = units.get(i);
      boolean covered = false;
      for (int j = 0; j < n; j++)
        if (j != i) {
          var v = units.get(j);
          if (v.x() == u.x() && v.z() == u.z() && v.y() == u.y() + 1) {
            covered = true;
            break;
          }
        }
      if (covered) continue;
      float x = u.x() * .25f + CoralShape.offsetX(o.seed()),
          y = (u.y() + 1) * .25f + .001f,
          z = u.z() * .25f + CoralShape.offsetZ(o.seed());
      var center = BiologyVisuals.orient(new float[] {x, y, z}, o.face(), o.x(), o.y(), o.z());
      int phase = Math.floorMod((int) o.seed() + i * 37, 255) - 127;
      var motion =
          new BiologyVisuals.Motion(
              109 + o.face() * 2 + (o.condition() > .45 ? 0 : 1),
              phase,
              0,
              center[0],
              center[1],
              center[2]);
      for (int petal = 0; petal < 2; petal++) {
        float a = petal == 0 ? -1 / 16f : 0, b = a + 1 / 16f;
        float[] quad = {
          x + a, y, z - 1 / 32f, x + b, y, z - 1 / 32f, x + b, y, z + 1 / 32f, x + a, y, z + 1 / 32f
        };
        out.emit(
            0,
            ((int) Math.round(255 * Math.min(1, o.biomass() - i)) << 24) | 0xc8acaa,
            "white",
            motion,
            BiologyVisuals.orient(quad, o.face(), o.x(), o.y(), o.z()),
            new float[] {0, 0, 1 / 16f, 0, 1 / 16f, 1 / 16f, 0, 1 / 16f});
      }
    }
  }
}
