package com.taremon.anchorlib.biology.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.EcologicalOrganism;
import com.taremon.anchorlib.ecology.*;

public final class InspectorSnapshot {
  private InspectorSnapshot() {}

  public static JsonObject individual(EcologicalOrganism organism) {
    var data = new JsonObject();
    data.addProperty("uuid", organism.ecologicalId().toString());
    data.addProperty("name", organism.readableLabel());
    data.addProperty("morphId", organism.morph().id());
    data.addProperty("guildId", organism.morph().guild().id());
    data.addProperty("mobile", organism.mobile());
    data.addProperty("hungerScore", organism.hungerScore());
    data.addProperty("energyScore", organism.energyScore());
    data.addProperty("happinessScore", organism.happinessScore());
    data.addProperty("age", organism.ecologicalAge());
    data.addProperty("simulationTime", organism.ecologicalTime());
    data.addProperty("simulationRate", organism.ecologicalRate());
    if (organism instanceof BiologicallyInspectable b) {
      BiologyDiagnostics.snapshot(b.biologyDiagnostics())
          .entrySet()
          .forEach(e -> data.add(e.getKey(), e.getValue()));
    }
    if (organism instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism b) {
      data.add("movementDiagnostics", b.movementDiagnostics());
      data.addProperty("waterRequirement", b.waterRequirement().name());
      if (b.hydrationState() != null && b.waterRequirement().needsDrinking())
        data.add("hydration", b.hydrationState().inspect());
    }
    com.taremon.anchorlib.biology.extension.BiologyExtensions.inspect(
        organism.ecologicalId(), (long) organism.ecologicalTime(), data);
    return data;
  }

  public static JsonArray population(EcosystemAnchor anchor) {
    var list = new JsonArray();
    for (var p : anchor.participants.values())
      if (p.ecologicallyActive() && p instanceof EcologicalOrganism organism)
        list.add(individual(organism));
    return list;
  }
}
