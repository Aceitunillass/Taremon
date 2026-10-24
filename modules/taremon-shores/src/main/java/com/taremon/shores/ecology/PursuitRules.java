package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** A finished/one-node path must never stand in for reaching the real prey. */
public final class PursuitRules {
  private PursuitRules() {}

  public static final double STRIKE_DISTANCE_SQUARED = 1.5;

  public static boolean finalApproach(double distanceSquared, boolean sweptSpaceClear) {
    return distanceSquared > STRIKE_DISTANCE_SQUARED && distanceSquared <= 9 && sweptSpaceClear;
  }

  public static boolean usableRoute(boolean canReach, int nodes) {
    return canReach && nodes > 1;
  }

  public static boolean canSteer(boolean pathFinished, boolean preciseApproach) {
    return !pathFinished || preciseApproach;
  }
}
