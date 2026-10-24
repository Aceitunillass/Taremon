package com.taremon.shores.audio.whale;

import java.util.*;

/** Small client-independent duplicate/late envelope guard, reset on every world change. */
public final class WhaleReception {
  private final LinkedHashMap<UUID, Long> seen = new LinkedHashMap<>();

  public boolean accept(UUID id, long issued, long start, long now) {
    seen.entrySet().removeIf(e -> now - e.getValue() > 1200);
    if (seen.containsKey(id) || now - issued > 40 || issued - now > 40 || now - start > 10)
      return false;
    seen.put(id, now);
    while (seen.size() > 512) seen.remove(seen.keySet().iterator().next());
    return true;
  }

  public void cancel(UUID id, long now) {
    seen.put(id, now);
    while (seen.size() > 512) seen.remove(seen.keySet().iterator().next());
  }

  public void clear() {
    seen.clear();
  }

  public int size() {
    return seen.size();
  }

  public static float gain(double distance, boolean listenerWater, boolean speakerWater) {
    if (!Double.isFinite(distance) || distance >= 105) return 0;
    double near = Math.max(0, 1 - distance / 105);
    return (float) (.85 * near * near * (listenerWater ? 1 : .12) * (speakerWater ? 1 : .4));
  }
}
