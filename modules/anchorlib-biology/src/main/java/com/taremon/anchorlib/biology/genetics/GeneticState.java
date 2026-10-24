package com.taremon.anchorlib.biology.genetics;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import net.minecraft.nbt.CompoundTag;

public final class GeneticState {
  private Genome17 genome;
  private GeneticProfile profile;

  public GeneticState(long seed) {
    set(Genome17.legacy(seed));
  }

  public Genome17 genome() {
    return genome;
  }

  public GeneticProfile profile() {
    return profile;
  }

  public void set(Genome17 g) {
    genome = g;
    profile = GeneticProfile.of(g);
  }

  public void save(CompoundTag t) {
    t.put("Genome17", genome.save());
  }

  public void load(CompoundTag t, long seed) {
    set(Genome17.loadOrMigrate(t, seed));
  }
}
