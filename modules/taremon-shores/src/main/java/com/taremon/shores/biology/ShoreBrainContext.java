package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.shores.ecology.EcosystemData;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Server acquisition boundary; the pipeline never retains or queries these world objects. */
public final class ShoreBrainContext {
  private ShoreBrainContext() {}

  /** AnimalPhysiology.exposure integrates deficit squared; exposure units alone are not ticks. */
  public static double exposureDeadline(double remainingExposure, double deficit) {
    if (remainingExposure <= 0) return 0;
    return Double.isFinite(deficit) && deficit > 0
        ? remainingExposure / (deficit * deficit) : Double.POSITIVE_INFINITY;
  }

  public static DecisionScope scope(BiologicalOrganism organism, DecisionContext.BiologicalInputs inputs) {
    if (!(organism instanceof Entity entity))
      throw new IllegalArgumentException("Individual Shores adapter requires its real body");
    var measured = organism.decisionPhysiology(inputs);
    // A fresh measured hit is distinct from a visually inferred threat or remembered fear.
    var signals = new ArrayList<>(measured.signals());
    if (signals.stream().noneMatch(s -> s.hazard() == InstinctSignals.Hazard.DAMAGE)
        && entity instanceof LivingEntity body && body.getLastHurtByMob() != null
        && body.tickCount >= body.getLastHurtByMobTimestamp()
        && body.tickCount - body.getLastHurtByMobTimestamp() < 40) {
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.DAMAGE,
          InstinctSignals.Urgency.CRITICAL,
          inputs.biology().threat(), 0,
          Set.of("FLEE", "ESCAPE", "SAFE", "HIDE", "CAMOUFLAGE", "DEFEND", "DEFEND_BROOD", "DEFEND_OYSTER"),
          "Recent real body damage; perceived threat alone is negotiable"));
    }
    return scope(entity, organism, new InstinctSignals(signals));
  }

  public static DecisionScope scope(Entity body, DecisionAgent organism, InstinctSignals signals) {
    if (!(body.level() instanceof ServerLevel level))
      throw new IllegalArgumentException("Decisions require the server simulation thread");
    var anchor = EcosystemData.get(level).anchors.get(organism.anchorId());
    return new DecisionScope(organism.anchorId(), level.dimension().location().toString(),
        anchor == null ? 0 : anchor.environment(level).revision(), BrainProfiles.of(organism.morph()), signals);
  }

  /** Existing exposure budgets, in simulation ticks. Infinity explicitly means no measured deadline. */
  public static InstinctSignals physiology(DecisionContext.BiologicalInputs inputs,
      double respiratoryTicks, double emersionTicks) {
    var signals = new ArrayList<InstinctSignals.Signal>();
    if (inputs.interruption().equals("HYPOXIA"))
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
          InstinctSignals.Urgency.CRITICAL, 1, Math.max(0, respiratoryTicks),
          Set.of("SURFACE", "BREATHE", "SEEK_WATER", "SEEK_MOISTURE", "HABITAT", "SEEK_HABITAT"),
          "Existing physiological hypoxia interrupt"));
    else if (inputs.learning().respiratoryStress() > 0)
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
          inputs.learning().respiratoryStress() >= .8 ? InstinctSignals.Urgency.URGENT : InstinctSignals.Urgency.ELEVATED,
          Math.min(1, inputs.learning().respiratoryStress()), Math.max(0, respiratoryTicks),
          Set.of("SURFACE", "BREATHE", "SEEK_WATER", "HABITAT", "SEEK_HABITAT"),
          "Read-only exposure budget from the body"));
    if (inputs.interruption().equals("DESICCATION"))
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.HYDRATION,
          InstinctSignals.Urgency.CRITICAL, 1, Math.max(0, emersionTicks),
          Set.of("SEEK_WATER", "SEEK_MOISTURE", "HABITAT", "SEEK_HABITAT", "DRINK", "SEARCH_WATER"),
          "Existing physiological emersion interrupt"));
    else if (inputs.needsDrinking() && inputs.water().isPresent() && inputs.water().getAsDouble() <= .2)
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.HYDRATION,
          InstinctSignals.Urgency.URGENT, 1 - inputs.water().getAsDouble(), Double.POSITIVE_INFINITY,
          Set.of("DRINK", "SEARCH_WATER"), "Existing low-water threshold; no fabricated deadline"));
    if (inputs.biology().hunger() >= .8)
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.NUTRITION,
          InstinctSignals.Urgency.URGENT, inputs.biology().hunger(), Double.POSITIVE_INFINITY,
          Set.of("FEED", "FORAGE", "FILTER", "SEDIMENT_FILTER", "GRAZE", "DEPOSIT_FEED", "FILTER_PLANKTON",
              "SUCTION_FEED", "MICRO_FEED", "LUNGE_FEED", "HUNT", "SCAVENGE", "VENTRAL_FEED",
              "GRAZE_ANEMONE", "GRAZE_CORAL", "GRAZE_POLYP", "GRAZE_SPONGE", "GRAZE_OPAL"),
          "Existing severe-hunger threshold; actual availability remains a provider/preflight gate"));
    return new InstinctSignals(signals);
  }
}

