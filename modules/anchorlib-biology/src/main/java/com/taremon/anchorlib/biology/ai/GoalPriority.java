package com.taremon.anchorlib.biology.ai;

/** User goal order. Parental care is survival, never sexual reproduction. */
public final class GoalPriority {
  private GoalPriority() {}

  public static int rank(NormalizedUtility.Candidate c) {
    if (c.hardInterrupt() || c.category().equals("SURVIVAL_TRANSIT")) return 0;
    if (c.category().equals("IMMEDIATE_NUTRITION") || c.category().equals("IMMEDIATE_HYDRATION")) return 1;
    if (c.category().equals("INFORMATION_GATHERING") || c.category().equals("ENVIRONMENTAL_NEED"))
      return 2;
    return switch (c.action()) {
      case "SEEK_MATE",
              "COURT",
              "RECEPTIVE",
              "CLONAL_BROOD",
              "NEST",
              "LAY_BROOD",
              "BROADCAST_SPAWN",
              "BUD",
              "GIVE_BIRTH",
              "RELEASE_LARVAE" ->
          1;
      case "HABITAT", "IMPROVE_HABITAT", "SETTLEMENT" -> 3;
      case "EXPLORE" -> 5;
      case "SOCIAL", "PREEN", "PLAY", "SHELL_PLAY", "CHICK_PLAY" -> 4;
      default ->
          c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION
              ? 2
              : c.ambient() ? 4 : 2;
    };
  }
}
