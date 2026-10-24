package com.taremon.shores.biology;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.FaunaMorph;

/** Air flight baseline = 2 ground units; applied only to active unsupported propulsion, not falling/drifting. */
public final class AquaticEffort {
  public static double multiplier(Morph m, boolean baby) {
    if (m == CnidarianMorph.JELLYFISH
        || m instanceof FaunaMorph n
            && (n == FaunaMorph.BLUE_WHALE
                || n == FaunaMorph.STINGRAY
                || n == FaunaMorph.FORAGER_FISH
                || n.zooid())) return 1;
    if (m == ShoreMorph.SEA_SLUG
        || m instanceof ShoreMorph shrimp && shrimp.shrimp()
        || m == FaunaMorph.SEAHORSE) return 2;
    if (!baby
        && (m == FaunaMorph.SHORE_CRAB
            || m instanceof ShoreMorph s && (s.bivalve() || s.guild == ShoreGuilds.GASTROPOD)))
      return 6;
    return 3;
  }

  public static boolean driftStop(double start, double current) {
    return Double.isFinite(start + current) && current >= start + .05;
  }

  private AquaticEffort() {}
}
