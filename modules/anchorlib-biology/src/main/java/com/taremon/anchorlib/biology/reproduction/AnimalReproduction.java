package com.taremon.anchorlib.biology.reproduction;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Persistent fertilization/commitment; birth material is withdrawn from real organic reserves. */
public final class AnimalReproduction {
  public UUID mate, brood;
  public Genome17 donor;
  public double reservedMass;
  public long courtshipStarted, cooldownUntil;
  public double gestation;
  public boolean fertilized, asexual;

  public boolean ready(
      long age,
      AnimalLifeHistory life,
      double hunger,
      double energy,
      double condition,
      double threat,
      double reserves,
      double habitat) {
    return !fertilized && life.reproductive(hunger, energy, condition, threat, true)
        && reserves >= (life.sex() == AnimalLifeHistory.Sex.FEMALE ? .8 : .2);
  }

  public void fertilize(Genome17 father, UUID partner, boolean clone) {
    donor = father;
    mate = partner;
    fertilized = true;
    asexual = clone;
    gestation = 0;
  }

  public void completed(long age, UUID brood) {
    this.brood = brood;
    fertilized = false;
    donor = null;
    mate = null;
    gestation = 0;
    reservedMass = 0;
    courtshipStarted = 0;
    cooldownUntil = 0;
  }

  public void save(CompoundTag tag) {
    var t = new CompoundTag();
    if (mate != null) t.putUUID("Mate", mate);
    if (brood != null) t.putUUID("Brood", brood);
    if (donor != null) t.put("DonorGenome17", donor.save());
    t.putLong("CourtshipStarted", courtshipStarted);
    t.putLong("CooldownUntil", cooldownUntil);
    t.putDouble("Gestation", gestation);
    t.putDouble("ReservedMass", reservedMass);
    t.putBoolean("Fertilized", fertilized);
    t.putBoolean("Asexual", asexual);
    tag.put("Reproduction", t);
  }

  private static double safe(double x) {
    return Double.isFinite(x) ? Math.max(0, x) : 0;
  }

  public void load(CompoundTag tag) {
    var t = tag.getCompound("Reproduction");
    mate = t.hasUUID("Mate") ? t.getUUID("Mate") : null;
    brood = t.hasUUID("Brood") ? t.getUUID("Brood") : null;
    donor = t.contains("DonorGenome17") ? Genome17.load(t.getCompound("DonorGenome17")) : null;
    courtshipStarted = Math.max(0, t.getLong("CourtshipStarted"));
    cooldownUntil = 0;
    gestation = Math.max(0, t.getDouble("Gestation"));
    reservedMass = safe(t.getDouble("ReservedMass"));
    fertilized = t.getBoolean("Fertilized") && donor != null;
    asexual = t.getBoolean("Asexual");
  }
}
