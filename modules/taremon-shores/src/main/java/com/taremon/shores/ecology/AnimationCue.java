package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.UUID;

/** Transient presentation events. Never pays tissue, changes fertility or runs perception in render. */
public final class AnimationCue {
  public static final byte STARTLE = 68,
      ACCEPT = 69,
      REJECT = 70,
      OBSERVE = 71,
      DELIVERY = 72,
      SENSORY = 73;
  private UUID stimulus;
  private long nextStartle;
  private byte event;
  private double started = -1000;
  private int serial;

  public boolean threat(UUID id, long tick) {
    if (id == null || id.equals(stimulus)) return false;
    stimulus = id;
    if (tick < nextStartle) return false;
    nextStartle = tick + 100;
    return true;
  }

  public void calm() {
    stimulus = null;
  }

  public boolean receive(byte cue, double clock) {
    if (cue < STARTLE || cue > SENSORY) return false;
    event = cue;
    started = clock;
    serial++;
    return true;
  }

  public byte event() {
    return event;
  }

  public int serial() {
    return serial;
  }

  public double elapsed(double clock) {
    return Math.max(0, clock - started);
  }

  public boolean active(double clock) {
    return started > -999
        && elapsed(clock)
            < (event == STARTLE
                ? 9
                : event == SENSORY || event == OBSERVE ? 28 : event == DELIVERY ? 60 : 18);
  }

  public static boolean sheltered(String state) {
    return state.contains("RETRACT")
        || state.contains("BURIED")
        || state.equals("SHELL_HIDDEN")
        || state.equals("SHELL_HIDING")
        || state.equals("REST_FILTERING");
  }

  public static boolean quiet(String state) {
    return java.util.Set.of(
            "IDLE", "SOCIAL", "MATERNAL_CARE", "INSPECT", "FORAGE_SCAN", "GUARD_NEST", "CHICK_IDLE")
        .contains(state);
  }

  public static boolean groomAllowed(
      boolean hermit,
      boolean baby,
      boolean shell,
      double energy,
      double hunger,
      double threat,
      boolean moving,
      boolean reproductive,
      long now,
      long after) {
    return hermit
        && !baby
        && shell
        && energy > .6
        && hunger < .4
        && threat < .08
        && !moving
        && !reproductive
        && now >= after;
  }
}
