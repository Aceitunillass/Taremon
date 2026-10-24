package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Atlas coordinates copied once per frame; interpolation matches TextureAtlasSprite exactly. */
public record WaveSprite(float u0, float u1, float v0, float v1, boolean flowing, Object identity) {
  public static WaveSprite of(TextureAtlasSprite s) {
    return new WaveSprite(
        s.getU0(),
        s.getU1(),
        s.getV0(),
        s.getV1(),
        s.contents().name().getPath().equals("block/water_flow"),
        s);
  }

  public float getU0() {
    return u0;
  }

  public float getU1() {
    return u1;
  }

  public float getV0() {
    return v0;
  }

  public float getV1() {
    return v1;
  }

  public float getU(float f) {
    return u0 + (u1 - u0) * f;
  }

  public float getV(float f) {
    return v0 + (v1 - v0) * f;
  }
}
