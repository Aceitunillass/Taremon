package com.taremon.anchorlib.biology.organism;

import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import net.minecraft.nbt.CompoundTag;

/** Reusable components; consumer entity fields remain adapters to physical native units. */
public final class BiologicalState {
  public final GeneticState genetics;
  public final AnimalLifeHistory lifecycle;
  public final AnimalReproduction reproduction = new AnimalReproduction();

  public BiologicalState(long seed, boolean hermaphrodite) {
    this(seed, seed, hermaphrodite);
  }

  public BiologicalState(long seed, long sexSeed, boolean hermaphrodite) {
    genetics = new GeneticState(seed);
    lifecycle = new AnimalLifeHistory(hermaphrodite, sexSeed);
  }

  public void save(CompoundTag tag) {
    tag.putInt("BiologyVersion", 1);
    genetics.save(tag);
    lifecycle.save(tag);
    reproduction.save(tag);
  }

  public void load(CompoundTag tag, long legacySeed) {
    genetics.load(tag, legacySeed);
    lifecycle.load(tag);
    reproduction.load(tag);
  }
}
