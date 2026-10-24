package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.action.TraitRequirement;

/** Passive knowledge from already-budgeted environment sampling. No independent world scan. */
public final class ResourceSurvey {
  private final java.util.Set<Long> observed = new java.util.HashSet<>();

  public void observe(long traits) {
    if (traits != 0) observed.add(traits);
  }

  public void clear() {
    observed.clear();
  }

  public boolean knows(TraitRequirement requirement) {
    for (long mask : observed) if (requirement.matches(mask)) return true;
    return false;
  }
}
