package com.taremon.anchorlib.environmentmodule.client;

/** Visual-only adaptation shared by displaced and physical water. Never changes eye-fluid/breathing state. */
final class WaterVision {
  private float ticks;
  private boolean active, underwater;

  void tick(boolean local, boolean submerged, float vanilla, boolean spectator) {
    if (!local) {
      clear();
      return;
    }
    if (!active) {
      ticks = vanilla <= .6f ? vanilla / .6f * 100 : 100 + (vanilla - .6f) / .4f * 500;
      active = true;
    }
    underwater = submerged;
    ticks = Math.max(0, Math.min(600, ticks + (submerged ? spectator ? 10 : 1 : -10)));
  }

  float value(float vanilla) {
    if (!active) return vanilla;
    if (!underwater) return 0;
    return Math.min(1, ticks / 100) * .6f + Math.max(0, (ticks - 100) / 500) * .4f;
  }

  void clear() {
    ticks = 0;
    active = underwater = false;
  }
}
