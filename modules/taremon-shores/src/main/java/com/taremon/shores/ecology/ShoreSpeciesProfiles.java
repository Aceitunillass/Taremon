package com.taremon.shores.ecology;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.biology.organism.SpeciesDescriptor;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import java.util.*;

/** Species data stays in Shores; Biology owns the descriptor and lifecycle contracts. */
public final class ShoreSpeciesProfiles {
  private static final EnumMap<ShoreMorph, SpeciesDescriptor> PROFILES =
      new EnumMap<>(ShoreMorph.class);

  static {
    for (var m : ShoreMorph.values()) {
      var modes = EnumSet.of(LocomotionMode.AQUATIC, LocomotionMode.GROUND);
      if (m == ShoreMorph.HERMIT_CRAB || m.shrimp()) modes.add(LocomotionMode.GROUND);
      if (!m.shrimp()) modes.add(LocomotionMode.BENTHIC_CRAWL);
      if (m.guild == ShoreGuilds.GASTROPOD
          || m == ShoreMorph.RAZOR_LIMPET
          || m == ShoreMorph.URCHIN) modes.add(LocomotionMode.CLIMB);
      if (com.taremon.shores.environment.PhysicalAffordances.knowsBurrow(m))
        modes.add(LocomotionMode.BURROW);
      if (m.bivalve()) modes.add(LocomotionMode.ANCHORED);
      var life = AnimalLifeProfiles.of(m);
      PROFILES.put(
          m,
          new SpeciesDescriptor(
              m,
              modes,
              m.bivalve(),
              life.maturation(),
              life.lifespan(),
              m.guild == ShoreGuilds.GASTROPOD && !m.shell.isEmpty()));
    }
  }

  public static SpeciesDescriptor of(ShoreMorph morph) {
    return PROFILES.get(morph);
  }

  public static final SpeciesDescriptor GULL =
      new SpeciesDescriptor(
          ShoreGuilds.GULL_MORPH,
          EnumSet.of(LocomotionMode.GROUND, LocomotionMode.AERIAL, LocomotionMode.WATER_SURFACE),
          false,
          AnimalLifeProfiles.GULL.maturation(),
          AnimalLifeProfiles.GULL.lifespan(),
          false);

  private ShoreSpeciesProfiles() {}
}
