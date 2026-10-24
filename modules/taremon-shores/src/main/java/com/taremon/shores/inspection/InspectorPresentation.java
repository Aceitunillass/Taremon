package com.taremon.shores.inspection;

import com.google.gson.*;
import com.taremon.shores.biology.CellResources;
import com.taremon.anchorlib.stats.Normalized;
import java.util.*;

/** Presentation only: stocks, physiology, decisions and persistence remain authoritative. */
public final class InspectorPresentation {
  private static final Set<String> RATIOS =
      Set.of(
          "Health",
          "Hunger",
          "Energy",
          "Happiness",
          "Habitat",
          "Growth",
          "Development",
          "Maturity",
          "Progress",
          "Water",
          "Thirst",
          "Oxygen",
          "Threat",
          "Population health",
          "Symbiont Health",
          "Hypoxia",
          "Respiratory oxygen",
          "Oxygen stress",
          "Physiological stress",
          "Incubation",
          "Reproduction",
          "Reproduction Progress",
          "Internal development",
          "Gestation",
          "Construction",
          "Integrity",
          "Coverage",
          "Fit",
          "Pearl",
          "Burial",
          "Territory strength",
          "Pigmentation",
          "Symbiotic pigmentation",
          "Symbiont pigmentation",
          "Temperature Stress",
          "Temperature",
          "Moisture",
          "Depth",
          "Light",
          "Salinity",
          "Hypoxic-cell fraction",
          "Coral Symbiont Health",
          "Defensive bioluminescence",
          "Sediment",
          "Structure",
          "Relocation concern",
          "Nutrient Factor",
          "Effective Light",
          "Circadian Photosynthesis Readiness",
          "Photosynthetic Light",
          "Tissue remaining",
          "Handling progress");
  private static final Set<String> MASS =
      Set.of(
          "Biomass",
          "Population mass",
          "Organic reserve",
          "AbioticMass",
          "Local detritus",
          "Local zooplankton",
          "AbioticMass available (cycle start)",
          "Coral Structure");

  public static void normalize(JsonObject fields) {
    for (String key : new ArrayList<>(fields.keySet())) {
      var v = fields.get(key);
      if (v.isJsonObject()) {
        normalize(v.getAsJsonObject());
        continue;
      }
      if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) continue;
      if (MASS.contains(key)) {
        fields.remove(key);
        fields.addProperty(key + " availability", CellResources.normalize(v.getAsDouble()));
      } else if (RATIOS.contains(key) || key.startsWith("Habitat / "))
        fields.addProperty(key, Normalized.score(v.getAsDouble(), 1));
    }
  }

  public static JsonArray scoreFields(JsonObject fields) {
    var keys = new JsonArray();
    for (var e : fields.entrySet())
      if (e.getValue().isJsonPrimitive()
          && e.getValue().getAsJsonPrimitive().isNumber()
          && (RATIOS.contains(e.getKey())
              || e.getKey().startsWith("Habitat / ")
              || e.getKey().endsWith(" availability"))) keys.add(e.getKey());
    return keys;
  }

  public static void anchor(JsonObject fields, int cells) {
    double scale =
        com.taremon.shores.biology.BiologyRates.get("resource_scale") * Math.max(1, cells);
    for (String key :
        List.of(
            "Phytoplankton",
            "Zooplankton",
            "Detritus Mass",
            "Abiotic Mass",
            "Coral biomass",
            "Macroalgae biomass"))
      if (fields.has(key)) {
        double m = CellResources.safe(fields.remove(key).getAsDouble());
        fields.addProperty(key + " availability", m / (m + scale));
      }
    normalize(fields);
  }

  private InspectorPresentation() {}
}
