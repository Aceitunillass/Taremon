package com.taremon.anchorlib.environmentmodule.client;

/** Deterministic lit opal foam texels, on the existing water face, never a second layer. */
public final class ShoreFoam {
  private ShoreFoam() {}

  public static float[] color(float r, float g, float b, int x, int z, double ticks) {
    int h = x * 7349 + z * 19391;
    h ^= h >>> 13;
    double phase = Math.floorMod(h, 628) / 100.,
        pulse = Math.pow(Math.max(0, Math.sin(ticks * .045 + phase)), 12);
    float mix = (float) (.48 + .16 * Math.floorMod(h, 7) / 6. + .20 * pulse);
    return new float[] {
      r * (1 - mix) + .90f * mix, g * (1 - mix) + .95f * mix, b * (1 - mix) + .97f * mix
    };
  }
}
