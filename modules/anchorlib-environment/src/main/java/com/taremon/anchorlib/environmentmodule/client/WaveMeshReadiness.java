package com.taremon.anchorlib.environmentmodule.client;

import java.util.HashMap;
import java.util.Map;

/** A new overlay waits for the actual replacement mesh, never an arbitrary warmup timer. */
public final class WaveMeshReadiness {
  private final Map<Long, Object> pending = new HashMap<>();

  public void request(long section, Object previousMesh) {
    pending.put(section, previousMesh);
  }

  public boolean requested(long section) {
    return pending.containsKey(section);
  }

  public boolean ready(long section, Object currentMesh, boolean dirty, boolean lightReady) {
    if (!lightReady) return false;
    var previous = pending.get(section);
    if (previous == null) return false;
    if (dirty || currentMesh == previous) return false;
    return true;
  }

  public void clear() {
    pending.clear();
  }
}
