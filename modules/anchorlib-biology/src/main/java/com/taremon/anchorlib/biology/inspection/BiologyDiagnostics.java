package com.taremon.anchorlib.biology.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;

/** One common Inspector schema for individuals and weighted cellular populations. */
public final class BiologyDiagnostics {
  public record State(
      UUID identity,
      String label,
      String morph,
      String ageStage,
      double age,
      double development,
      double hunger,
      double energy,
      double happiness,
      String intent,
      String action,
      String mode,
      String target,
      String reproduction,
      JsonObject genome,
      JsonArray candidates,
      JsonObject suitability) {}

  public static final com.taremon.anchorlib.inspection.InspectorExtension<State> PANEL =
      new com.taremon.anchorlib.inspection.InspectorExtension<>() {
        public String id() {
          return "Biology";
        }

        public Optional<JsonObject> snapshot(State subject) {
          return Optional.of(BiologyDiagnostics.snapshot(subject));
        }
      };

  public static JsonObject snapshot(State state) {
    var out = new JsonObject();
    out.addProperty("uuid", state.identity().toString());
    out.addProperty("name", state.label());
    out.addProperty("morph", state.morph());
    out.addProperty("biologyVersion", 1);
    out.addProperty("ageStage", state.ageStage());
    out.add(
        "age", Double.isFinite(state.age()) ? new JsonPrimitive(state.age()) : JsonNull.INSTANCE);
    out.add(
        "development",
        Double.isFinite(state.development())
            ? new JsonPrimitive(NormalizedUtility.unit(state.development()))
            : JsonNull.INSTANCE);
    out.addProperty("hungerScore", NormalizedUtility.unit(state.hunger()));
    out.addProperty("energyScore", NormalizedUtility.unit(state.energy()));
    out.addProperty("happinessScore", NormalizedUtility.unit(state.happiness()));
    out.addProperty("intent", state.intent());
    out.addProperty("action", state.action());
    out.addProperty("movementMode", state.mode());
    out.addProperty("target", state.target());
    out.addProperty("reproduction", state.reproduction());
    out.add("genome", state.genome());
    out.add("utilityCandidates", state.candidates());
    var suitability = state.suitability().deepCopy();
    if (!suitability.has("limitingFactor"))
      suitability.addProperty("limitingFactor", "consumer profile");
    if (!suitability.has("hardGate")) suitability.addProperty("hardGate", "");
    if (!suitability.has("factors")) suitability.add("factors", new JsonObject());
    out.add("habitatSuitability", suitability);
    return out;
  }

  private BiologyDiagnostics() {}
}
