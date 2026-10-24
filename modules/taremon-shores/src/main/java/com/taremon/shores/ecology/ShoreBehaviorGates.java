package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

public final class ShoreBehaviorGates {
  private ShoreBehaviorGates() {}

  public static boolean mobile(
      ShoreMorph morph, boolean baby, boolean pelagic, boolean buried, boolean finalAttached) {
    if (buried || finalAttached) return false;
    return !morph.bivalve()
        || baby
        || pelagic
        || morph == ShoreMorph.CLAM
        || morph == ShoreMorph.MUSSEL;
  }

  public static boolean hunt(ShoreMorph morph, boolean baby) {
    return !baby && (morph == ShoreMorph.MUREX || morph.predatoryShrimp());
  }

  public static boolean reproduce(boolean baby) {
    return !baby;
  }
}
