package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;

/** Continuous curves shared by physical props and per-frame presentation. */
public final class SceneMotion {
  public static double smooth(double value) {
    double x = Math.max(0, Math.min(1, value));
    return x * x * (3 - 2 * x);
  }

  public static double envelope(double progress) {
    return smooth(progress / .15) * (1 - smooth((progress - .85) / .15));
  }

  public static Vec3 shellOffset(double progress, Vec3 original, float yaw) {
    double f = envelope(progress);
    var play =
        ColonialHost.toWorld(
            new Vec3(
                .12 * Math.sin(progress * Math.PI * 4),
                .2 + .45 * Math.abs(Math.sin(progress * Math.PI * 4)),
                -.65),
            Vec3.ZERO,
            yaw);
    return original.lerp(play, f);
  }

  public static double abdomen(double progress) {
    return smooth(progress / .3) * (1 - smooth((progress - .65) / .35));
  }

  private SceneMotion() {}
}
