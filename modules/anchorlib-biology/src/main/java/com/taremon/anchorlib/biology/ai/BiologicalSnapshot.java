package com.taremon.anchorlib.biology.ai;

import java.util.*;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.ai.*;

public record BiologicalSnapshot(
    UUID organismId,
    long simulationTime,
    double hunger,
    double energy,
    double happiness,
    double health,
    double threat,
    double habitat,
    String ageStage,
    double reproductiveReadiness,
    GeneticProfile genome,
    String currentIntent,
    TargetKey currentTarget,
    long commitmentAge,
    String locomotionState,
    String shellState,
    String familyState) {
  public BiologicalSnapshot {
    Objects.requireNonNull(organismId);
    Objects.requireNonNull(genome);
    hunger = UtilityEngine.unit(hunger);
    energy = UtilityEngine.unit(energy);
    happiness = UtilityEngine.unit(happiness);
    health = UtilityEngine.unit(health);
    threat = UtilityEngine.unit(threat);
    habitat = UtilityEngine.unit(habitat);
    reproductiveReadiness = UtilityEngine.unit(reproductiveReadiness);
  }
}
