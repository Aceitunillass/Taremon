package com.taremon.shores.client;

import net.minecraft.resources.ResourceLocation;

/** Eye presentation is independent of clips; deterministic individual phase, simulation-time pause. */
public final class Blink {
  private Blink() {}

  public static boolean closed(String action, double time, int seed) {
    String a = action.toUpperCase(java.util.Locale.ROOT);
    if (a.contains("REST") || a.contains("SLEEP") || a.contains("DREAM")) return true;
    if (a.contains("DEATH")) return false;
    double period = 145 + Math.floorMod(seed, 73),
        phase = (time + Math.floorMod(seed, 113)) % period;
    return phase >= 0 && phase < 4 || phase >= 9 && phase < 12 && Math.floorMod(seed, 3) == 0;
  }

  public static ResourceLocation texture(
      ResourceLocation open, String action, double time, int seed) {
    return closed(action, time, seed)
        ? open.withPath(open.getPath().replace(".png", "_closed.png"))
        : open;
  }
}
