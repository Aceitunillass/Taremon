package com.taremon.anchorlib.environmentmodule.sky;

import java.util.List;

/** World-aligned half-block cube, eight native texels per face. Offsets are in model pixels. */
public final class LocalSunCube {
  public static final float HALF_PIXELS = 4;
  public static final List<float[]> FACES =
      List.of(
          new float[] {-4, -4, -4, -4, 4, -4, 4, 4, -4, 4, -4, -4},
          new float[] {4, -4, 4, 4, 4, 4, -4, 4, 4, -4, -4, 4},
          new float[] {-4, -4, 4, -4, 4, 4, -4, 4, -4, -4, -4, -4},
          new float[] {4, -4, -4, 4, 4, -4, 4, 4, 4, 4, -4, 4},
          new float[] {-4, 4, -4, -4, 4, 4, 4, 4, 4, 4, 4, -4},
          new float[] {-4, -4, 4, -4, -4, -4, 4, -4, -4, 4, -4, 4});

  private LocalSunCube() {}
}
