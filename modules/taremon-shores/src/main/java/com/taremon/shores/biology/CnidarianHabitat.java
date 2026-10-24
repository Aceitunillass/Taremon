package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.suitability.SuitabilityEngine;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.ecology.CnidarianMorph;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import java.util.*;
import static com.taremon.anchorlib.biology.suitability.SuitabilityEngine.*;

/** Real local inputs, hard gates first, minimum factor. Light cannot fund carnivore growth. */
public final class CnidarianHabitat {
  public record Inputs(
      boolean available,
      double temperature,
      double moisture,
      double oxygen,
      double salinity,
      double depth,
      double light,
      double zoo,
      double support,
      double metres) {
    public Inputs(
        boolean available,
        double temperature,
        double moisture,
        double oxygen,
        double salinity,
        double depth,
        double light,
        double zoo,
        double support) {
      this(
          available,
          temperature,
          moisture,
          oxygen,
          salinity,
          depth,
          light,
          zoo,
          support,
          Double.NaN);
    }
  }

  public static double support(CnidarianMorph morph, long mask) {
    double score = 0;
    if ((mask & SubstrateTraits.BIOGENIC.bit) != 0) score = .8;
    if ((mask & SubstrateTraits.ROUGH.bit) != 0) score = Math.max(score, .85);
    if ((mask & SubstrateTraits.CONSOLIDATED.bit) != 0) score = Math.max(score, .75);
    if ((mask & SubstrateTraits.CALCAREOUS.bit) != 0) score = Math.max(score, .65);
    if (morph == CnidarianMorph.ANEMONE) {
      if ((mask & SubstrateTraits.GRANULAR.bit) != 0) score = 1;
      if ((mask & SubstrateTraits.MUDDY.bit) != 0) score = Math.max(score, .85);
    }
    return score;
  }

  public static Result evaluate(CnidarianMorph m, boolean medusa, Inputs i, GeneticProfile g) {
    var niche = com.taremon.shores.ecology.EnvironmentalNiche.of(m.name());
    double wet = medusa ? .90 : m == CnidarianMorph.ANEMONE ? .70 : .80;
    return SuitabilityEngine.evaluate(
        List.of(
            new Gate("available", i.available, "local environment unavailable"),
            new Gate("moisture", i.moisture >= wet, "not aquatic enough"),
            new Gate("oxygen", i.oxygen > .025, "hypoxia"),
            new Gate("support", medusa || i.support > 0, "attachment lost")),
        List.of(
            new Factor("temperature", i.temperature, v -> niche.temperature(v, g.plasticity())),
            new Factor("moisture", i.moisture, v -> unit((v - .65) / .30)),
            new Factor(
                "oxygen", i.oxygen, v -> unit((v - .025) / (.18 / g.oxygenTolerance() - .025))),
            new Factor("salinity", i.salinity, v -> niche.salt(v, g.plasticity())),
            new Factor(
                "depth",
                i.depth,
                v ->
                    Double.isFinite(i.metres)
                        ? niche.depth(i.metres, g.plasticity())
                        : band(
                            v,
                            medusa ? .45 : m == CnidarianMorph.ANEMONE ? .35 : .25,
                            medusa ? .60 : m == CnidarianMorph.ANEMONE ? .55 : .50)),
            new Factor("light", i.light, v -> .90 + .10 * band(v, medusa ? .50 : .40, 1)),
            new Factor("food", i.zoo, v -> abundance(v, 2)),
            new Factor("support", i.support, v -> medusa ? 1 : v)));
  }

  private CnidarianHabitat() {}
}
