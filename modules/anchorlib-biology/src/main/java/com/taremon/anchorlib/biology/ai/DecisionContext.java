package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import com.taremon.anchorlib.ai.TargetKey;
import com.taremon.anchorlib.ai.DecisionBudget;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.google.gson.JsonObject;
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

  /** The biological part of a decision, captured once on its simulation thread. This is
   * not a reusable scoped context: dimension and sensor/memory revisions must come from
   * the host adapter before constructing DecisionContext. No revision is invented here. */
  public record BiologicalInputs(
      BiologicalSnapshot biology,
      CreatureCapabilities capabilities,
      Habitat habitat,
      LearningFrame learning,
      String interruption,
      boolean needsDrinking,
      OptionalDouble water) {
    public BiologicalInputs {
      Objects.requireNonNull(biology);
      Objects.requireNonNull(capabilities);
      Objects.requireNonNull(habitat);
      Objects.requireNonNull(learning);
      Objects.requireNonNull(interruption);
      Objects.requireNonNull(water);
      if (biology.simulationTime() != learning.now())
        throw new IllegalArgumentException("Biology and learning must share their sample time");
    }

    public static BiologicalInputs capture(BiologicalOrganism organism) {
      // Read each scalar once. Neither learning nor per-candidate adaptation may resample it.
      var habitat = Habitat.fromInspection(organism.biologicalSuitability());
      long now = (long) organism.ecologicalTime();
      double hunger = organism.hungerScore(), energy = organism.energyScore(),
          happiness = organism.happinessScore(), health = organism.healthScore(),
          threat = organism.threatScore();
      var hydration = organism.hydrationState();
      OptionalDouble water = hydration == null ? OptionalDouble.empty() : OptionalDouble.of(hydration.water);
      var reproduction = organism.reproductionState();
      var biology = new BiologicalSnapshot(
          organism.ecologicalId(), now, hunger, energy, happiness, health, threat, habitat.score(),
          organism.lifeHistoryState().stage().name(),
          NeedCurves.reproduction(hunger, energy, happiness, habitat.score()),
          organism.geneticState().profile(), organism.biologicalIntent(),
          TargetKey.parse(organism.biologicalTarget()),
          Math.max(0, now - organism.decisionState().commitment.started()),
          organism.currentLocomotionMode().name(), organism.shellState(), organism.familyState());
      var learning = new LearningFrame(
          organism.learningAction(), hunger, energy, health, happiness, threat,
          habitat.available() ? habitat.score() : -1,
          reproduction.fertilized, reproduction.brood == null ? "" : reproduction.brood.toString(),
          now, organism.passiveFlowAvailable(), water.isPresent() ? 1 - water.getAsDouble() : 0,
          organism.shelterScore(), organism.respiratoryStressScore());
      return new BiologicalInputs(biology, organism.capabilities(), habitat, learning,
          organism.physiologicalActionInterrupt(), organism.waterRequirement().needsDrinking(), water);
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

    /** Compatibility boundary for existing suitability adapters. Only finite observed
     * values become factors; missing/malformed data must not create physiological distress. */
    public static Habitat fromInspection(JsonObject inspection) {
      Objects.requireNonNull(inspection);
      var score = number(inspection, "score");
      var factors = new LinkedHashMap<String, Double>();
      if (inspection.has("factors") && inspection.get("factors").isJsonObject()) {
        var source = inspection.getAsJsonObject("factors");
        for (String key : source.keySet()) {
          var value = number(source, key);
          if (value.isPresent()) factors.put(key, UtilityEngine.unit(value.getAsDouble()));
        }
      }
      return new Habitat(score.isPresent() ? UtilityEngine.unit(score.getAsDouble()) : 0,
          score.isPresent() && !text(inspection, "limitingFactor").equals("unavailable"),
          text(inspection, "hardGate"), factors);
    }

    private static String text(JsonObject source, String key) {
      return source.has(key) && source.get(key).isJsonPrimitive() ? source.get(key).getAsString() : "";
    }

    private static OptionalDouble number(JsonObject source, String key) {
      if (!source.has(key) || !source.get(key).isJsonPrimitive()) return OptionalDouble.empty();
      try {
        double value = source.get(key).getAsDouble();
        return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
      } catch (NumberFormatException | UnsupportedOperationException ignored) {
        return OptionalDouble.empty();
      }
    }
  }
}
