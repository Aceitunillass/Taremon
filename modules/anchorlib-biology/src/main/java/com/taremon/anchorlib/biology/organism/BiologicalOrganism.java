package com.taremon.anchorlib.biology.organism;

import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.google.gson.JsonObject;
import java.util.*;

/** Composition boundary for entity and aggregate adapters; no inheritance or species rules. */
public interface BiologicalOrganism extends DecisionAgent {
  default CreatureCapabilities capabilities() {
    return new CreatureCapabilities(
        CreatureCapabilities.fromModes(locomotionModes()).bits() | morph().capabilities());
  }

  default String learningAction() {
    return decisionState().commitment.action();
  }

  default boolean passiveFlowAvailable() {
    return false;
  }

  default double shelterScore() {
    return 0;
  }

  default double respiratoryStressScore() {
    return 0;
  }

  /** Capture once per decision; adapters with custom physiology can override this boundary. */
  default com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs decisionInputs() {
    return com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs.capture(this);
  }

  /** Host physiology reports hazards without advancing metabolism or deriving them from proposals. */
  default com.taremon.anchorlib.biology.ai.InstinctSignals decisionPhysiology(
      com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs inputs) {
    return com.taremon.anchorlib.biology.ai.InstinctSignals.NONE;
  }

  default com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame learningFrame() {
    var h = biologicalSuitability();
    double habitat =
        h.has("score")
                && (!h.has("limitingFactor")
                    || !h.get("limitingFactor").getAsString().equals("unavailable"))
            ? h.get("score").getAsDouble()
            : -1;
    var r = reproductionState();
    return new com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame(
        learningAction(),
        hungerScore(),
        energyScore(),
        healthScore(),
        happinessScore(),
        threatScore(),
        habitat,
        r.fertilized,
        r.brood == null ? "" : r.brood.toString(),
        (long) ecologicalTime(),
        passiveFlowAvailable(),
        hydrationState() == null ? 0 : hydrationState().thirst(),
        shelterScore(),
        respiratoryStressScore());
  }

  default WaterRequirement waterRequirement() {
    return WaterRequirement.MARINE;
  }

  default HydrationState hydrationState() {
    return null;
  }

  default double airSusceptibility() {
    return .65;
  }

  default double airFlowUseSkill() {
    return .55;
  }

  default double airCompensation() {
    return .55;
  }

  default double fluidSusceptibility() {
    return .55;
  }

  default double fluidFlowUseSkill() {
    return .55;
  }

  default double fluidCompensation() {
    return .55;
  }

  default com.taremon.anchorlib.biology.environment.FlowResponse.Traits flowTraits(
      com.taremon.anchorlib.biology.locomotion.LocomotionMode mode) {
    double susceptible =
        !mobile()
            ? 0
            : mode == LocomotionMode.AERIAL
                ? airSusceptibility()
                : mode == LocomotionMode.AQUATIC
                    ? fluidSusceptibility()
                    : mode == LocomotionMode.BENTHIC_CRAWL ? fluidSusceptibility() * .18 : 0;
    return new com.taremon.anchorlib.biology.environment.FlowResponse.Traits(
        susceptible,
        mode == LocomotionMode.AERIAL ? airFlowUseSkill() : fluidFlowUseSkill(),
        mode == LocomotionMode.AERIAL ? airCompensation() : fluidCompensation());
  }

  com.taremon.anchorlib.biology.ai.BiologicalDecisionState decisionState();

  default String shellState() {
    return "";
  }

  default String familyState() {
    return reproductionState().fertilized ? "FERTILIZED" : "";
  }

  default String physiologicalActionInterrupt() {
    return "";
  }

  default boolean biologicalActionComplete() {
    String action = decisionState().commitment.action();
    long duration = Math.max(0, (long) ecologicalTime() - decisionState().commitment.started());
    return switch (action) {
      case "REST" -> energyScore() >= .85;
      case "RECOVER" -> healthScore() >= .98;
      case "SOCIAL", "FAMILY_RETURN", "FAMILY" -> duration >= 80;
      case "PREEN" -> duration >= 100;
      default -> false;
    };
  }

  default boolean orderedLifeGoals() {
    return false;
  }

  default double healthScore() {
    return 1;
  }

  default double threatScore() {
    return 0;
  }

  default com.taremon.anchorlib.biology.ai.BiologicalSnapshot biologicalSnapshot() {
    var suitability = biologicalSuitability();
    double habitat = suitability.has("score") ? suitability.get("score").getAsDouble() : 0;
    return new com.taremon.anchorlib.biology.ai.BiologicalSnapshot(
        ecologicalId(),
        (long) ecologicalTime(),
        hungerScore(),
        energyScore(),
        happinessScore(),
        healthScore(),
        threatScore(),
        habitat,
        lifeHistoryState().stage().name(),
        com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(
            hungerScore(), energyScore(), happinessScore(), habitat),
        geneticState().profile(),
        biologicalIntent(),
        com.taremon.anchorlib.ai.TargetKey.parse(biologicalTarget()),
        Math.max(0, (long) ecologicalTime() - decisionState().commitment.started()),
        currentLocomotionMode().name(),
        shellState(),
        familyState());
  }

  GeneticState geneticState();

  AnimalLifeHistory lifeHistoryState();

  AnimalReproduction reproductionState();

  Set<LocomotionMode> locomotionModes();

  LocomotionMode currentLocomotionMode();

  String biologicalIntent();

  String biologicalAction();

  String biologicalTarget();

  NormalizedUtility.Decision biologicalDecision();

  JsonObject biologicalSuitability();

  default JsonObject movementDiagnostics() {
    var d = new JsonObject();
    d.addProperty("mode", currentLocomotionMode().name());
    d.addProperty("target", biologicalTarget());
    return d;
  }

  default NeedState needState() {
    return new NeedState(hungerScore(), energyScore(), happinessScore());
  }

  default com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State biologyDiagnostics() {
    return new com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State(
        ecologicalId(),
        readableLabel(),
        morph().id(),
        lifeHistoryState().stage().name(),
        ecologicalAge(),
        lifeHistoryState().development(),
        hungerScore(),
        energyScore(),
        happinessScore(),
        biologicalIntent(),
        biologicalAction(),
        currentLocomotionMode().name(),
        biologicalTarget(),
        reproductionState().fertilized ? "FERTILIZED" : "AVAILABLE / COOLDOWN",
        geneticState().genome().inspect(EnumSet.allOf(Genome17.Locus.class)),
        biologicalDecision().debug(),
        biologicalSuitability());
  }

  record NeedState(double hunger, double energy, double happiness) {
    public NeedState {
      hunger = NormalizedUtility.unit(hunger);
      energy = NormalizedUtility.unit(energy);
      happiness = NormalizedUtility.unit(happiness);
    }
  }

  default java.util.Set<com.taremon.anchorlib.biology.genetics.Genome17.Locus> expressedGenes() {
    return java.util.EnumSet.allOf(com.taremon.anchorlib.biology.genetics.Genome17.Locus.class);
  }
}
