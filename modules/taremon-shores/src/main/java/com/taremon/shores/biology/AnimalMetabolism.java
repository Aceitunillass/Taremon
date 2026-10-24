package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;

/** Paid digestion: food becomes organic waste, dissolved minerals and a bounded organic reserve. */
public final class AnimalMetabolism {
  public double reserve = .25;

  /** One ordinary paid brood plus a small maintenance margin; capacity remains four. */
  public static final double FORAGING_RESERVE = 1;

  public double feedingNeed(double hunger) {
    return Math.max(com.taremon.anchorlib.biology.ai.NeedCurves.feed(hunger),
        .8 * CellResources.clamp((FORAGING_RESERVE - reserve) / FORAGING_RESERVE));
  }

  /** Food can satisfy hunger and reserves simultaneously; never add those demands twice. */
  public double foodDemand(double requested, double hunger, double satiation, double efficiency) {
    double need = Math.max(satiation > 0 ? CellResources.clamp(hunger) / satiation : 0,
        efficiency > 0 ? Math.max(0, FORAGING_RESERVE - reserve) / efficiency : 0);
    return Math.min(CellResources.safe(requested), need);
  }

  public void ingest(CellResources cell, double paid) {
    paid = CellResources.safe(paid);
    double organic = paid * CellResources.clamp(BiologyRates.get("animal_detritus_fraction")),
        mineral =
            Math.min(
                paid - organic,
                paid * CellResources.clamp(BiologyRates.get("animal_abiotic_fraction"))),
        retained = Math.max(0, paid - organic - mineral);
    double stored = Math.min(Math.max(0, 4 - reserve), retained);
    reserve += stored;
    cell.add(CellResources.Resource.DETRITUS, organic + retained - stored);
    cell.add(CellResources.Resource.ABIOTIC, mineral);
  }

  /** paid must already have been removed from the real food source. Overflow is excreted once. */
  public void ingest(CellResources cell, double paid, double efficiency) {
    paid = CellResources.safe(paid);
    double assimilated = paid * CellResources.clamp(efficiency),
        stored = Math.min(Math.max(0, 4 - reserve), assimilated);
    reserve += stored;
    double rejected = paid - stored;
    cell.add(CellResources.Resource.DETRITUS, rejected * .9);
    cell.add(CellResources.Resource.ABIOTIC, rejected * .1);
  }

  public double respire(CellResources c, double size, double ticks) {
    if (!(ticks > 0)) return 0;
    double requested = Math.min(reserve, size * BiologyRates.get("animal_respiration") * ticks),
        ratio = BiologyRates.get("respiratory_oxygen");
    double burned = ratio > 0 ? OxygenEcology.consume(c, requested * ratio) / ratio : 0;
    reserve = Math.max(0, reserve - burned);
    c.add(CellResources.Resource.ABIOTIC, burned);
    return burned;
  }

  /** Air oxygen is implicit; paid organic matter still returns to the existing mineral circuit. */
  public double expendInAir(CellResources c, double size, double ticks) {
    double burned =
        Math.min(reserve, Math.max(0, size * ticks) * BiologyRates.get("animal_respiration"));
    reserve -= burned;
    c.add(CellResources.Resource.ABIOTIC, burned);
    return burned;
  }

  public void save(CompoundTag t) {
    t.putDouble("OrganicReserve", reserve);
  }

  public void load(CompoundTag t) {
    reserve =
        t.contains("OrganicReserve")
            ? Math.min(4, CellResources.safe(t.getDouble("OrganicReserve")))
            : .25;
  }
}
