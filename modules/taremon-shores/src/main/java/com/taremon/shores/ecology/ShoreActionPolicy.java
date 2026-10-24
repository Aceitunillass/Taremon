package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Optional work must yield to self-preservation. Values are precise tenths of a displayed point. */
public final class ShoreActionPolicy {
  private ShoreActionPolicy() {}

  public static String family(String state) {
    if (state.startsWith("EXPLORE_")) return "EXPLORE";
    return switch (state) {
      case "DRILLING",
              "APPROACH_PREY",
              "FEED",
              "REGULATORY_HUNT",
              "FEEDING_HUNT",
              "DEFEND_OYSTER",
              "AMBUSH" ->
          "HUNT";
      case "SEEK_SUBSTRATE" -> "SUBSTRATE";
      case "SHELL_SEARCH", "INSPECT_SHELL", "SHELL_SWITCH", "SHELL_SNATCH" -> "SHELL";
      case "FORAGE", "GRAZE" -> "FORAGE";
      case "FAMILY_TRAVEL",
              "PATROL",
              "BONDED_FOLLOW",
              "SHELL_PLAY",
              "CURIOUS_EXCURSION",
              "TERRITORIAL_CHASE",
              "TERRITORIAL_DISPLAY",
              "TERRITORIAL_FIGHT" ->
          "ACTIVE";
      default -> "";
    };
  }

  private static final com.taremon.anchorlib.ai.ActionBudget.Limits LIMITS =
      new com.taremon.anchorlib.ai.ActionBudget.Limits(.5f, .25f, .3f, 100, 250, 900, 950, 200);

  public static String reason(
      int se,
      int e,
      int sh,
      int h,
      float sHealth,
      float health,
      float max,
      long elapsed,
      long limit) {
    return health < sHealth
        ? "health loss"
        : e <= 80 ? "critically low energy" : h >= 980 ? "critical hunger" : "";
  }

  public static boolean nutritionOrSurvivalTravel(String intent) {
    return java.util.Set.of(
            "HUNT",
            "FORAGE",
            "FEED",
            "FILTER",
            "SEDIMENT_FILTER",
            "GRAZE",
            "DEPOSIT_FEED",
            "FILTER_PLANKTON",
            "SUCTION_FEED",
            "MICRO_FEED",
            "LUNGE_FEED",
            "SCAVENGE",
            "VENTRAL_FEED",
            "GRAZE_ANEMONE",
            "GRAZE_CORAL",
            "GRAZE_POLYP",
            "GRAZE_SPONGE",
            "GRAZE_OPAL",
            "EXPLORE",
            "HABITAT",
            "SEEK_WATER",
            "SEEK_MOISTURE",
            "ESCAPE",
            "FLEE")
        .contains(intent);
  }

  public static boolean hiddenPrey(float burial, String state) {
    return burial > 0 || BurrowPose.buried(state);
  }

  public static double points(int precise) {
    return Math.max(0, Math.min(1000, precise)) / 10.0;
  }
}
