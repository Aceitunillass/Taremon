package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environmentmodule.sky.PlanetoidModel;

/** Moon is 1/4 block across eight texels: each texel is 1/32 block. A meteor voxel uses 2x2. */
public final class MeteorSurface {
  public static final double TEXEL_BLOCK_SIZE = 1. / 32;

  public static float[] uv(PlanetoidModel.Voxel v, int face, int corner) {
    int x = face < 2 ? v.x() : face < 4 ? v.z() : v.x(), y = face < 4 ? v.y() : v.z();
    float left = Math.floorMod(x + 1, 4) / 4f, top = Math.floorMod(y + 1, 4) / 4f;
    return new float[] {
      left + (corner == 1 || corner == 2 ? .25f : 0), top + (corner >= 2 ? .25f : 0)
    };
  }

  private MeteorSurface() {}
}
