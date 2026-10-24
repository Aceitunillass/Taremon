package com.taremon.shores.biology;

import java.util.Locale;

/** Rest suppresses active locomotion only. Passive current advection, gravity and buoyancy remain physical. */
public final class RestingMotion {
  private RestingMotion() {}

  public static boolean quiet(String action) {
    if (action == null) return false;
    String state = action.toUpperCase(Locale.ROOT);
    return state.contains("REST") || state.contains("SLEEP") || state.equals("RECOVER");
  }
}
