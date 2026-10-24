package com.taremon.anchorlib.biology.organism;

/** Physiology, not a locomotion mode: a marine crawler is still marine. */
public enum WaterRequirement {
  MARINE,
  AMPHIBIOUS,
  TERRESTRIAL_AERIAL;

  public boolean needsDrinking() {
    return this == TERRESTRIAL_AERIAL;
  }
}
