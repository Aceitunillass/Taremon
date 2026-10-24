package com.taremon.anchorlib.time;

/** Logical scheduling plus a fixed world-time ceiling: no backlog replay, one pass at most. */
public final class SimulationWorkGate {
  private long nextWorld = Long.MIN_VALUE;

  public boolean allow(long worldTick, int minimumWorldInterval) {
    if (worldTick < nextWorld) return false;
    nextWorld = worldTick + Math.max(1, minimumWorldInterval);
    return true;
  }

  public static boolean maintenance(long worldTick, java.util.UUID id, int interval) {
    return Math.floorMod(worldTick + SimulationClock.phase(id, interval), interval) == 0;
  }
}
