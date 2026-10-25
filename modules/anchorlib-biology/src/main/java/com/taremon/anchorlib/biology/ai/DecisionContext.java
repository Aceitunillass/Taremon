package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import java.util.*;

/** One immutable decision sample. Contains values and IDs, never world/entity/NBT references. */
public record DecisionContext(
    UUID anchorId,
    String dimensionId,
    Versions versions,
    BrainProfile profile,
    BiologicalSnapshot biology,
    CreatureCapabilities capabilities,
    Habitat habitat,
    LearningFrame learning,
    UtilityEngine.Commitment commitment) {
  public DecisionContext {
    Objects.requireNonNull(dimensionId);
    if (dimensionId.isBlank()) throw new IllegalArgumentException("Missing dimension scope");
    Objects.requireNonNull(versions);
    Objects.requireNonNull(profile);
    Objects.requireNonNull(biology);
    Objects.requireNonNull(capabilities);
    Objects.requireNonNull(habitat);
    Objects.requireNonNull(learning);
    Objects.requireNonNull(commitment);
    if (biology.simulationTime() < 0 || biology.simulationTime() != learning.now())
      throw new IllegalArgumentException("Decision and learning must share a simulation sample");
  }

  /** Reuse is valid only in the same cycle, scope and source revisions. */
  public boolean validFor(UUID anchor, String dimension, long now, Versions current) {
    return Objects.equals(anchorId, anchor)
        && dimensionId.equals(dimension)
        && biology.simulationTime() == now
        && versions.equals(current);
  }

  public record Versions(long environment, long perception, long memory) {
    public Versions {
      if (environment < 0 || perception < 0 || memory < 0)
        throw new IllegalArgumentException("Negative observation revision");
    }
  }

  /** Unknown habitat is explicit; a missing sample is not evidence of a hostile environment. */
  public record Habitat(double score, boolean available, String physicalGate, Map<String, Double> factors) {
    public Habitat {
      if (!Double.isFinite(score) || score < 0 || score > 1)
        throw new IllegalArgumentException("Habitat score must be normalized");
      Objects.requireNonNull(physicalGate);
      factors = Map.copyOf(factors);
      for (var value : factors.values())
        if (!Double.isFinite(value) || value < 0 || value > 1)
          throw new IllegalArgumentException("Habitat factors must be normalized");
    }

    public static Habitat unavailable() { return new Habitat(0, false, "", Map.of()); }
  }
}
