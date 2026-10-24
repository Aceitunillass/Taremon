package com.taremon.shores.audio;

import java.util.Set;

/** Read-only presentation of the action the existing Utility AI already chose. */
public final class FaunaSoundPolicy {
  public record Context(
      String morph,
      String action,
      boolean baby,
      boolean water,
      boolean feeding,
      boolean flying,
      boolean alarm,
      boolean dawn) {}

  public record Cue(String name, int duration, int interval, boolean bubbles, boolean priority) {}

  private static Cue cue(String name, int duration, int interval) {
    return new Cue(name, duration, interval, false, false);
  }

  public static Cue choose(Context c) {
    String a = c.action.toUpperCase();
    boolean fear =
        c.alarm
            || a.contains("FLEE")
            || a.contains("ESCAPE")
            || a.contains("DEFEND")
            || a.contains("ALARM");
    if (c.morph.equals("GULL")) {
      if (fear)
        return new Cue(
            c.baby ? "gull_chick_call" : "gull_alarm", c.baby ? 26 : 30, 120, false, true);
      if (a.contains("REST") || a.equals("DEATH")) return null;
      if (c.baby)
        return Set.of("CHICK_BEG", "CHICK_RECEIVE", "CHICK_IDLE").contains(a)
            ? cue("gull_chick_call", 26, 220)
            : null;
      if (Set.of("FEED_CHICK", "GUARD_NEST", "INCUBATE", "RETURN_NEST", "MATERNAL_CARE").contains(a)
          || a.contains("FAMILY")
          || a.contains("COLONY")) return cue("gull_family_call", 37, 300);
      if (a.contains("COURT") || a.equals("SOCIAL")) return cue("gull_social", 34, 280);
      if (c.flying) return cue("gull_flight_call", 35, 340);
      return cue("gull_contact", 19, c.dawn ? 200 : 520);
    }
    if (c.morph.equals("CHONKY_SHRIMP")) {
      if (fear) return new Cue("chonky_startle", 19, 120, false, true);
      if (a.contains("TERRITORIAL")) return cue("chonky_territorial", 23, 280);
      return a.contains("EXPLORE")
              || a.contains("SOCIAL")
              || a.contains("INSPECT")
              || a.contains("CURIOUS")
              || a.equals("PATROL")
          ? cue("chonky_curious", 23, 420)
          : null;
    }
    if (c.morph.equals("HERMIT_CRAB")) {
      if (fear) return new Cue("hermit_fear", 19, 120, false, true);
      if (a.contains("SOCIAL") || a.contains("COURT") || a.contains("MATERNAL"))
        return cue("hermit_social_long", 43, 420);
      return a.contains("EXPLORE")
              || a.equals("SHELL_GROOM")
              || a.equals("INSPECT_SHELL")
              || a.equals("SHELL_PLAY")
          ? cue("hermit_calm", 19, 520)
          : null;
    }
    if (Set.of("CLAM", "MUSSEL", "OYSTER", "RAZOR_LIMPET").contains(c.morph)) {
      if (a.equals("BURROWING")) return cue("bivalve_burrow", 28, 220);
      if (a.contains("RETRACT")
          || a.equals("CURIOUS_OPEN")
          || a.equals("EMERGING")
          || a.equals("SHELL_SWITCH")) return cue("bivalve_shell_move", 22, 220);
      return c.water && c.feeding ? new Cue("bivalve_bubbles", 18, 400, true, false) : null;
    }
    if (c.morph.equals("BORING_SPONGE"))
      return c.water && c.feeding ? new Cue("boring_sponge_bubbles", 20, 440, true, false) : null;
    if (c.morph.equals("SHORE_CRAB"))
      return fear ? new Cue("shore_crab_flee_threat", 26, 120, false, true) : null;
    if (c.morph.equals("SEAHORSE"))
      return c.water
              && !a.contains("REST")
              && (c.feeding || a.contains("SOCIAL") || a.contains("COURT") || a.contains("FORAGE"))
          ? cue("seahorse_generic_click", 25, 360)
          : null;
    return null;
  }

  public static float beak(double elapsed, int length) {
    if (elapsed < 0 || elapsed >= length) return 0;
    double envelope = Math.min(1, elapsed / 2) * Math.min(1, (length - elapsed) / 5);
    return (float) (envelope * (20 + 12 * Math.max(0, Math.sin(elapsed * .65))));
  }
}
