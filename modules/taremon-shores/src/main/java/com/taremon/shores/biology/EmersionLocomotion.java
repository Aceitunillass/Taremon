package com.taremon.shores.biology;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.fauna.FaunaMorph;

/** Active locomotion only; basal metabolism, recovery and passive falling are unaffected. */
public final class EmersionLocomotion {
  public static double speed(Morph m, boolean wet) {
    return wet
        ? 1
        : m == ShoreMorph.SEA_SLUG
            ? .5
            : m instanceof ShoreMorph s && s.shrimp() ? s == ShoreMorph.CRAYFISH ? .85 : .65 : 1;
  }

  public static double cost(Morph m, boolean wet) {
    return wet
        ? 1
        : m == ShoreMorph.SEA_SLUG
            ? 5
            : m instanceof ShoreMorph s && s.shrimp()
                ? s == ShoreMorph.CRAYFISH ? 1.5 : 3
                : m == FaunaMorph.SEA_STAR || m == FaunaMorph.SEA_CUCUMBER ? 2 : 1;
  }

  private EmersionLocomotion() {}
}
