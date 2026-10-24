package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Relative metabolic cost for the same elapsed simulation time. */
public final class GullLocomotionCost {
  public static double multiplier(boolean aerial, boolean moving) {
    return aerial ? 2.5 : moving ? 1 : .75;
  }

  private GullLocomotionCost() {}
}
