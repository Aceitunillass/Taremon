package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;

/** Independent physiological needs; happiness never aliases health. */
public final class NeedCurves {
  private NeedCurves() {}

  public static double feed(double h) {
    return UtilityEngine.smoothstep(.18, .82, h);
  }

  public static double forage(double h) {
    return UtilityEngine.smoothstep(.25, .90, h);
  }

  public static double rest(double e) {
    return UtilityEngine.smoothstep(.10, .80, 1 - e);
  }

  public static double health(double hp) {
    return UtilityEngine.smoothstep(.05, .60, 1 - hp);
  }

  public static double wellbeing(double p) {
    return UtilityEngine.smoothstep(.20, .80, 1 - p);
  }

  public static double condition(double hp, double p) {
    return Math.max(health(hp), .75 * wellbeing(p));
  }

  public static double habitat(double s) {
    return UtilityEngine.smoothstep(.20, .75, 1 - s);
  }

  public static double safety(double t, double risk) {
    return UtilityEngine.smoothstep(.08 + .14 * risk, .80, t);
  }

  public static double reproduction(double h, double e, double p, double s) {
    return UtilityEngine.smoothstep(
        .50, .85, UtilityEngine.unit(.40 + .20 * e + .15 * p + .15 * s + .10 * (1 - h)));
  }

  public static double reproductiveDampening(double h, double e, double t, double hp) {
    return (.10 + .90 * (1 - UtilityEngine.unit(h)))
        * (.10 + .90 * UtilityEngine.unit(e))
        * (.10 + .90 * (1 - UtilityEngine.unit(t)))
        * (.10 + .90 * UtilityEngine.unit(hp));
  }
}
