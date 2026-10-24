package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;

/** Unfogged sky and weather passes must never bypass water's optical boundary. */
public final class AtmosphereVisibility {
  private AtmosphereVisibility() {}

  public static boolean visible(FogType medium) {
    return medium == FogType.NONE;
  }

  public static boolean visible(Camera camera) {
    return visible(camera.getFluidInCamera());
  }
}
