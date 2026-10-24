package com.taremon.anchorlib.ai;

/** Scope one budget to one decision cycle, never one budget per provider. */
public final class DecisionBudget {
  public static final int MAX_PROPOSALS = 24,
      MAX_PER_FAMILY = 3,
      MAX_SENSOR_ENTITIES = 16,
      MAX_ATTEMPTS = 3;
  private int paths, attempts;

  public boolean path() {
    return paths++ == 0;
  }

  public boolean attempt() {
    return attempts++ < MAX_ATTEMPTS;
  }

  public int pathRequests() {
    return Math.min(1, paths);
  }

  public static boolean sense(long now, java.util.UUID id) {
    return Math.floorMod(now - Math.floorMod(id.hashCode(), 10), 40) == 0;
  }
}
