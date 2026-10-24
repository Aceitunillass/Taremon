package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;
import java.util.random.RandomGenerator;

/** Each hatch is a new weighted draw; unsuitable Morphs have exactly zero probability. */
public final class WeightedHatching {
  private WeightedHatching() {}

  public static Optional<ShoreMorph> draw(
      Map<ShoreMorph, Double> suitability, RandomGenerator random) {
    return com.taremon.anchorlib.biology.reproduction.WeightedOutcome.draw(
        List.of(ShoreMorph.values()), suitability, random);
  }
}
