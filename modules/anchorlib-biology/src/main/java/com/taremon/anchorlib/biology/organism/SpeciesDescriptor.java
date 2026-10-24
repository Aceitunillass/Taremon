package com.taremon.anchorlib.biology.organism;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import java.util.*;

/** Consumer data, never an allowlist of Shores species. */
public record SpeciesDescriptor(
    Morph morph,
    Set<LocomotionMode> modes,
    boolean hermaphrodite,
    long maturationTicks,
    long lifespanTicks,
    boolean abandonJuvenileAttachment) {
  public SpeciesDescriptor {
    Objects.requireNonNull(morph);
    modes = Set.copyOf(modes);
    if (modes.isEmpty() || maturationTicks <= 0 || lifespanTicks <= 0)
      throw new IllegalArgumentException("Invalid biological descriptor");
  }

  public long lifespan(GeneticProfile profile) {
    return Math.max(maturationTicks * 4, (long) (lifespanTicks * profile.longevity()));
  }
}
