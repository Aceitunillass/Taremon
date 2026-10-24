package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;

/** Simulation-tick gameplay baselines, not claims of real zoological lifespan. */
public final class AnimalLifeProfiles {
  private AnimalLifeProfiles() {}

  public record Profile(long maturation, long lifespan) {
    public long lifespan(GeneticProfile genes) {
      return Math.max(maturation * 4, (long) (lifespan * genes.longevity()));
    }
  }

  public static Profile of(ShoreMorph morph) {
    return switch (morph) {
      case CLAM -> new Profile(24000, 960000);
      case MUSSEL -> new Profile(18000, 720000);
      case OYSTER -> new Profile(36000, 1200000);
      case URCHIN -> new Profile(48000, 1440000);
      case RAZOR_LIMPET -> new Profile(20000, 600000);
      case TURBAN_SNAIL, SEA_SLUG -> new Profile(24000, 480000);
      case MUREX -> new Profile(30000, 720000);
      case HERMIT_CRAB -> new Profile(32000, 960000);
      case CHONKY_SHRIMP -> new Profile(16000, 360000);
      case MANTIS_SHRIMP -> new Profile(28000, 960000);
      case PRAWN -> new Profile(16000, 480000);
      case CRAYFISH -> new Profile(32000, 1200000);
    };
  }

  public static final Profile GULL = new Profile(48000, 1920000);
}
