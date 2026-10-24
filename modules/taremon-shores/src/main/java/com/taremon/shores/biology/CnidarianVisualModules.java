package com.taremon.shores.biology;

/** Bounded render-instance keys and simulation-scaled fractional time; no ecological state. */
public final class CnidarianVisualModules {
  private CnidarianVisualModules() {}

  public static double interpolate(double current, double target, int steps) {
    return steps <= 0 ? target : current + (target - current) / steps;
  }

  public static long instanceId(int entityId, int slot) {
    if (slot < 0 || slot >= 256) throw new IllegalArgumentException("visual slot");
    return ((long) entityId << 8) | slot;
  }

  public static float animationPartial(float partial, double rate, boolean paused) {
    return paused ? 0 : partial * (float) rate;
  }
}
