package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** State-based locomotion policy, independent of the species' swimming ability. */
public final class RetractionPhysics {
  private RetractionPhysics() {}

  public static boolean blocksPropulsion(String state) {
    return switch (state) {
      case "REST",
              "RECOVER",
              "SLEEP",
              "BABY_REST",
              "LARVAL_REST",
              "REST_FILTERING",
              "EXPLORATION_REST",
              "ACTION_RECOVERY",
              "EMERSION_REST",
              "BURROWING",
              "BURIED",
              "BURIED_FILTERING",
              "BURIED_REST",
              "RETRACTING",
              "RETRACTED",
              "HOLDFAST_RETRACTING",
              "HOLDFAST_RETRACTED",
              "EMERGING",
              "SHELL_HIDING",
              "SHELL_HIDDEN",
              "SHELL_EMERGING" ->
          true;
      default -> false;
    };
  }

  public static boolean holdsSurface(String state) {
    return state.equals("HOLDFAST_RETRACTING") || state.equals("HOLDFAST_RETRACTED");
  }

  /** Remove leftover upward thrust and accelerate downwards before moving. */
  public static double sinkingVelocity(double previousY) {
    return Math.min(0, previousY) * .8 - .04;
  }
}
