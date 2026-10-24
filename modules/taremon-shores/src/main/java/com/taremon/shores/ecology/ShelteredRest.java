package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.Set;

/** A completed retraction hides soft anatomy; recovery is not stationary activity. */
public final class ShelteredRest {
  private ShelteredRest() {}

  public static int activationCost(String intent, String state) {
    return recovers(intent, state)
            || Set.of(
                    "IDLE",
                    "CHICK_IDLE",
                    "ACTION_RECOVERY",
                    "EXPLORATION_REST",
                    "BURIED_REST",
                    "REST_FILTERING",
                    "SLEEP",
                    "BABY_REST",
                    "LARVAL_REST")
                .contains(state)
        ? 0
        : 1;
  }

  public static boolean hidden(String state) {
    return Set.of("RETRACTED", "HOLDFAST_RETRACTED", "REST_FILTERING", "BURIED_REST")
        .contains(state);
  }

  public static boolean recovers(String intent, String state) {
    return Set.of("REST", "RECOVER", "FLOAT_REST").contains(intent)
        || Set.of("REST", "CHICK_REST", "RECOVER", "CHICK_RECOVER").contains(state);
  }
}
