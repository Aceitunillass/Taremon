package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.suitability.SuitabilityEngine;
import com.taremon.shores.ecology.EnvironmentalNiche;
import java.util.*;

/** The sponge's existing local habitat calculation, shared by runtime and reference inspection. */
public final class SpongeHabitat {
  public static SuitabilityEngine.Result evaluate(boolean available, boolean aquatic,
      boolean oxygenKnown, double temperature, double metres, double salt, double oxygen,
      double detritus, double minerals, GeneticProfile genes) {
    if (!available) return new SuitabilityEngine.Result(0,"unavailable",
        "cached temperature/depth unavailable",Map.of());
    if (!aquatic || !oxygenKnown) return new SuitabilityEngine.Result(0,"water",
        "water or oxygen unavailable",Map.of());
    var niche=EnvironmentalNiche.of("BORING_SPONGE");
    var factors=new LinkedHashMap<String,Double>();
    factors.put("temperature",niche.temperature(temperature,genes.plasticity()));
    factors.put("salinity",niche.salt(salt,genes.plasticity()));
    factors.put("depth",niche.depth(metres,genes.plasticity()));
    factors.put("oxygen",SuitabilityEngine.unit((oxygen-.025)/(.2/genes.oxygenTolerance()-.025)));
    factors.put("food",CellResources.normalize(detritus*.65+minerals*.08));
    return SuitabilityEngine.fromScores(factors);
  }
  private SpongeHabitat() {}
}
