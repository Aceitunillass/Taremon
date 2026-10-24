package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;

/** Algal credit labels a subset of OrganicReserve, never a second material pool.
 * Gameplay composite: temporary kleptoplasty and anemone mimicry. */
public final class SeaSlugPhysiology {
  public double algalCredit;
  public final ProducerFlux flux = new ProducerFlux();

  public void retainedAlgae(double before, double after) {
    algalCredit = Math.min(CellResources.safe(after), algalCredit + Math.max(0, after - before));
  }

  public double photosynthesize(
      CellResources c, AnimalMetabolism metabolism, double light, double ticks, boolean resting) {
    algalCredit = Math.min(algalCredit, CellResources.safe(metabolism.reserve));
    light = c.aquatic ? CellResources.clamp(light) : 0;
    flux.reset(light, resting ? 0 : 1, c.abiotic);
    flux.ticks = CellResources.safe(ticks);
    double desired =
        resting
            ? 0
            : Math.min(
                Math.min(algalCredit, Math.max(0, 4 - metabolism.reserve)),
                algalCredit * .000035 * light * flux.ticks);
    flux.photosynthesis(c, desired, 1);
    double made = flux.growth;
    metabolism.ingest(c, made, 1);
    flux.produce(c, made);
    algalCredit = Math.max(0, algalCredit - made) * Math.exp(-.000025 * flux.ticks);
    return made;
  }

  public void save(CompoundTag t) {
    t.putDouble("SlugAlgalCredit", algalCredit);
  }

  public void load(CompoundTag t, double reserve) {
    algalCredit =
        Math.min(CellResources.safe(reserve), CellResources.safe(t.getDouble("SlugAlgalCredit")));
  }
}
