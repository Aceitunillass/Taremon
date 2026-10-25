package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import com.taremon.anchorlib.ai.TargetKey;
import com.taremon.anchorlib.ai.DecisionBudget;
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
    Observations observations,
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
    Objects.requireNonNull(observations);
    Objects.requireNonNull(commitment);
    if (biology.simulationTime() < 0 || biology.simulationTime() != learning.now())
      throw new IllegalArgumentException("Decision and learning must share a simulation sample");
    for (var cue : observations.memories())
      if (cue.learnedAt() > biology.simulationTime())
        throw new IllegalArgumentException("A decision cannot use a future memory");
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

  /** Relevant local samples only; amounts are simulation mass, not normalized scores. */
  public record Observations(
      InstinctSignals physiology,
      List<ObservedTarget> perception,
      Map<String, Double> resources,
      List<MemoryCue> memories) {
    public static final Observations EMPTY = new Observations(InstinctSignals.NONE,List.of(),Map.of(),List.of());
    public Observations {
      Objects.requireNonNull(physiology);
      perception = List.copyOf(perception);
      resources = Map.copyOf(resources);
      memories = List.copyOf(memories);
      if (perception.size() > DecisionBudget.MAX_SENSOR_ENTITIES || resources.size() > 32
          || memories.size() > AdaptiveExperience.CAPACITY)
        throw new IllegalArgumentException("Decision sample exceeds its local budget");
      for (var resource : resources.entrySet())
        if (resource.getKey().isBlank() || !Double.isFinite(resource.getValue()) || resource.getValue() < 0)
          throw new IllegalArgumentException("Invalid observed resource mass");
    }
  }

  public record ObservedTarget(TargetKey target, double distanceSquared, double objectiveRisk) {
    public ObservedTarget {
      Objects.requireNonNull(target);
      if (Double.isNaN(distanceSquared) || distanceSquared < 0 || !Double.isFinite(objectiveRisk)
          || objectiveRisk < 0 || objectiveRisk > 1)
        throw new IllegalArgumentException("Invalid perceived target");
    }
  }

  /** A bounded association view, not an additional learning store or a copy of all memories. */
  public record MemoryCue(String action, TargetKey target, double predictedValue, double confidence, long learnedAt) {
    public MemoryCue {
      Objects.requireNonNull(action);
      Objects.requireNonNull(target);
      if (action.isBlank() || !Double.isFinite(predictedValue) || predictedValue < -1 || predictedValue > 1
          || !Double.isFinite(confidence) || confidence < 0 || confidence > 1 || learnedAt < 0)
        throw new IllegalArgumentException("Invalid contextual memory cue");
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
