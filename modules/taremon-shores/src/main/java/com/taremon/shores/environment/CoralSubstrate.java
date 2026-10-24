package com.taremon.shores.environment;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.biology.CellResources;

/** Generic continuous trait enrichment on top of the actual physical substrate. */
public final class CoralSubstrate {
  private CoralSubstrate() {}

  public static double bonus(SubstrateTraits trait, double structure) {
    return CellResources.clamp(structure)
        * switch (trait) {
          case BIOGENIC -> 1;
          case CALCAREOUS -> .8;
          case ROUGH -> .65;
          case POROUS -> .55;
          case CONSOLIDATED -> .30;
          case GRANULAR, MUDDY -> 0;
        };
  }

  public static double value(long physical, SubstrateTraits trait, double structure) {
    return CellResources.clamp(((physical & trait.bit) != 0 ? 1 : 0) + bonus(trait, structure));
  }

  public static double any(long physical, long acceptable, double structure) {
    double best = 0;
    for (var trait : SubstrateTraits.values())
      if ((acceptable & trait.bit) != 0) best = Math.max(best, value(physical, trait, structure));
    return best;
  }
}
