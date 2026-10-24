package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Explicit, testable defense/opening policy. Normal escape retains the shell. */
public final class BivalveBehavior {
  private BivalveBehavior() {}

  /** Mean-one stroke modulation: strongest during valve closure; no extra displacement. */
  public static double propulsion(long tick) {
    return .2 + 1.6 * (.5 - .5 * Math.sin(tick * Math.PI / 8));
  }

  public static boolean starvationGape(int hunger, int unpaidTicks) {
    return hunger >= 700 && unpaidTicks >= 600;
  }

  public static boolean emergencyAbandon(
      double healthRatio, double drillingRatio, int blockedAttempts, int dangerTicks) {
    return blockedAttempts >= 3
        && (drillingRatio >= .80 || healthRatio <= .25 && dangerTicks >= 80);
  }

  public static float opening(String kind, String state, boolean gape, long tick) {
    if (kind.startsWith("baby_")) kind = kind.substring(5);
    if (java.util.Set.of("COURTSHIP", "RECEPTIVE", "INSEMINATED", "LAY_BROOD").contains(state)) {
      double pulse = Math.sin(tick * Math.PI / 12);
      return (float) (.35 + .35 * pulse * pulse);
    }
    if (state.equals("SHELL_FLEE")) {
      double s = Math.sin(tick * Math.PI / 16);
      return (float) (.12 + .88 * s * s);
    }
    if (java.util.Set.of(
            "BURROWING",
            "BURIED",
            "BURIED_REST",
            "RETRACTING",
            "RETRACTED",
            "HOLDFAST_RETRACTING",
            "HOLDFAST_RETRACTED",
            "NATURAL_DECLINE",
            "VENOM_DEFENSE",
            "IDLE",
            "REST",
            "SLEEP",
            "REST_FILTERING",
            "ACTION_RECOVERY",
            "MOIST_REFUGE",
            "SHELL_HIDING",
            "SHELL_HIDDEN",
            "FLEE",
            "PANIC_RUN")
        .contains(state)) return 0;
    if (java.util.Set.of("FILTERING", "BUILD_SHELL", "BURIED_FILTERING", "HOLDFAST_FILTERING")
            .contains(state)
        && !gape) {
      double length = kind.equals("oyster_shell") ? 100 : kind.equals("mussel_shell") ? 100 : 80;
      double f = (tick % length) / length;
      double opening = kind.equals("mussel_shell") ? .08 : kind.equals("oyster_shell") ? .12 : .10;
      double inhale =
          f < .2
              ? .55 + .45 * f / .2
              : f < .8 ? 1 + .10 * Math.sin((f - .2) * Math.PI * 4) : 1 - .06 * (f - .8) / .2;
      return (float) (opening * inhale);
    }
    if (kind.equals("mussel_shell"))
      return gape || state.equals("FOODLESS_GAPE")
          ? 1
          : java.util.Set.of("FILTERING", "BUILD_SHELL", "HOLDFAST_FILTERING").contains(state)
              ? .08f
              : 0;
    if (state.equals("CURIOUS_OPEN") || state.equals("FOODLESS_GAPE")) return 1;
    if (state.equals("IDLE")) return 0;
    return kind.equals("clam_shell") ? .08f : kind.equals("oyster_shell") ? 0f : 1;
  }
}
