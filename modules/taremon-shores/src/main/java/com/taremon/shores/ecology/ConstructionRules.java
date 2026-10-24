package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

public final class ConstructionRules {
  private ConstructionRules() {}

  public static boolean canBuild(int hunger, int energy) {
    return hunger < TestBalance.GROWTH_HUNGER && energy >= TestBalance.GROWTH_ENERGY;
  }

  public static boolean needsRest(int energy, boolean alreadyResting) {
    return energy < TestBalance.GROWTH_ENERGY || alreadyResting && energy < 500;
  }
}
