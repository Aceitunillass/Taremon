package com.taremon.shores.reef;

import com.taremon.shores.biology.*;

/** Finite GAMEPLAY mineral conversion. Debit all inputs before returning digestive products. */
public final class SpongeReefDiet {
  public record Meal(
      double detritus,
      double abiotic,
      double assimilated,
      double salt,
      double hungerRelief,
      double oxygen) {
    public double mass() {
      return detritus + abiotic;
    }
  }

  private SpongeReefDiet() {}

  public static Meal consume(
      CellResources c, AnimalMetabolism m, double demand, boolean ocean, double energy) {
    if (!c.aquatic || !c.oxygenKnown || c.oxygen <= .025 || !(demand > 0) || energy < .1)
      return new Meal(0, 0, 0, 0, 0, 0);
    double mineralBefore = c.abiotic, detritus = c.consume(CellResources.Resource.DETRITUS, demand);
    double requested = Math.min(mineralBefore, Math.max(0, demand - detritus));
    // Abiotic conversion has a real energetic/oxidative cost and a poor organic yield.
    double oxygen = OxygenEcology.consume(c, requested * .08),
        abiotic = c.take(CellResources.Resource.ABIOTIC, Math.min(requested, oxygen / .08));
    double salt = ocean ? c.hydrology.queueBiogenicSalt(c.salinity, abiotic * .002) : 0;
    double potential = detritus * .65 + abiotic * .08,
        stored = Math.min(Math.max(0, 4 - m.reserve), potential);
    m.reserve += stored;
    double rejectedDetritus = detritus * (1 - .65),
        rejectedMineral = abiotic * (1 - .08) - salt,
        overflow = potential - stored;
    c.add(CellResources.Resource.DETRITUS, rejectedDetritus * .1);
    c.add(CellResources.Resource.ABIOTIC, rejectedDetritus * .9 + rejectedMineral + overflow);
    return new Meal(detritus, abiotic, stored, salt, detritus * 2 + abiotic * .5, oxygen);
  }
}
