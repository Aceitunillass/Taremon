package com.taremon.shores.fauna;

import com.taremon.shores.ecology.HabitatProfiles;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.suitability.SuitabilityEngine;
import java.util.*;

public final class FaunaHabitat {
  public static double sediment(long s) {
    return (s
                & (SubstrateTraits.GRANULAR.bit
                    | SubstrateTraits.MUDDY.bit
                    | SubstrateTraits.BIOGENIC.bit))
            != 0
        ? 1
        : .12;
  }

  public static double structure(long s, double algae, double coral) {
    double solid =
        (s
                    & (SubstrateTraits.ROUGH.bit
                        | SubstrateTraits.POROUS.bit
                        | SubstrateTraits.BIOGENIC.bit))
                != 0
            ? .85
            : .2;
    return Math.max(
        solid, Math.max(SuitabilityEngine.abundance(algae, 1), SuitabilityEngine.unit(coral)));
  }

  public static HabitatProfiles.Result evaluate(
      FaunaMorph m, HabitatProfiles.Context context, HabitatProfiles.Inputs i, GeneticProfile g) {
    return evaluate(m, context, i, g, 0);
  }

  public static HabitatProfiles.Result evaluate(
      FaunaMorph m,
      HabitatProfiles.Context context,
      HabitatProfiles.Inputs i,
      GeneticProfile g,
      double visiblePrey) {
    var gates =
        List.of(
            new SuitabilityEngine.Gate(
                "available",
                i.available()
                    && Double.isFinite(
                        i.temperature()
                            + i.moisture()
                            + i.depthLight()
                            + i.salinity()
                            + (m == FaunaMorph.BLUE_WHALE ? 0 : i.oxygen())),
                "cached environment unavailable"),
            new SuitabilityEngine.Gate(
                "moisture", i.moisture() >= m.moisture, "insufficient moisture"),
            new SuitabilityEngine.Gate(
                "oxygen", m == FaunaMorph.BLUE_WHALE || i.oxygen() > .025, "critical oxygen"));
    var factors = new ArrayList<SuitabilityEngine.Factor>();
    var niche = com.taremon.shores.ecology.EnvironmentalNiche.of(m.name());
    factors.add(
        new SuitabilityEngine.Factor(
            "temperature", i.temperature(), v -> niche.temperature(v, g.plasticity())));
    if (Double.isFinite(i.waterDepthMetres()))
      factors.add(
          new SuitabilityEngine.Factor(
              "depth", i.waterDepthMetres(), v -> niche.depth(v, g.plasticity())));
    else
      factors.add(
          new SuitabilityEngine.Factor(
              "depth",
              i.depthLight(),
              v -> SuitabilityEngine.band(v, m.depth, m.width * g.plasticity())));
    factors.add(
        new SuitabilityEngine.Factor(
            "oxygen",
            i.oxygen(),
            v ->
                m == FaunaMorph.BLUE_WHALE
                    ? 1
                    : SuitabilityEngine.unit((v - .025) / (.2 / g.oxygenTolerance() - .025))));
    factors.add(
        new SuitabilityEngine.Factor("salinity", i.salinity(), v -> niche.salt(v, g.plasticity())));
    if (Double.isFinite(i.light()))
      factors.add(
          new SuitabilityEngine.Factor(
              "light", i.light(), v -> .85 + .15 * SuitabilityEngine.band(v, .45, 1)));
    if (m.cucumber())
      factors.add(new SuitabilityEngine.Factor("sediment", sediment(i.substrate()), v -> v));
    if (m == FaunaMorph.SHORE_CRAB || m == FaunaMorph.SEAHORSE)
      factors.add(
          new SuitabilityEngine.Factor(
              "structure",
              structure(
                  i.substrate(),
                  i.macroalgae(),
                  Math.max(i.coralStructure(), i.anemoneStructure())),
              v ->
                  m == FaunaMorph.SHORE_CRAB && context == HabitatProfiles.Context.ADULT
                      ? .5 + .5 * v
                      : v));
    factors.add(
        new SuitabilityEngine.Factor(
            "food",
            com.taremon.shores.biology.LocalFeeding.foodValue(
                m, i.phyto(), i.macroalgae(), i.detritus(), i.prey(), visiblePrey),
            v -> .2 + .8 * SuitabilityEngine.abundance(v, 1)));
    var r = SuitabilityEngine.evaluate(gates, factors);
    return new HabitatProfiles.Result(r.score(), r.limiting(), r.hardGate(), r.factors());
  }

  private FaunaHabitat() {}
}
