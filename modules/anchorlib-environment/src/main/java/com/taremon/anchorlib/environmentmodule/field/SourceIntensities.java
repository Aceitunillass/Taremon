package com.taremon.anchorlib.environmentmodule.field;

import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.*;

/** Datapack intensities are independent from the small, stable source-trait catalog. */
public final class SourceIntensities {
  private static volatile Map<String, Map<ResourceLocation, Double>> values = Map.of();

  private SourceIntensities() {}

  public static double get(String trait, ResourceLocation source, double fallback) {
    return values.getOrDefault(trait, Map.of()).getOrDefault(source, fallback);
  }

  public static void reload(ResourceManager manager) {
    Map<String, Map<ResourceLocation, Double>> next = new HashMap<>();
    for (String namespace : List.of("anchorlib_environment", "taremon_shores"))
      for (var resource :
          manager.getResourceStack(
              ResourceLocation.fromNamespaceAndPath(
                  namespace, "environment/source_intensities.json")))
        try (var reader = resource.openAsReader()) {
          var data = JsonParser.parseReader(reader).getAsJsonObject();
          for (String trait :
              List.of(
                  "moisture_source",
                  "heat_source",
                  "cold_source",
                  "salinity_source",
                  "freshening_source")) {
            var entries = next.computeIfAbsent(trait, k -> new HashMap<>());
            if (data.has(trait))
              for (var entry : data.getAsJsonObject(trait).entrySet()) {
                var id = ResourceLocation.parse(entry.getKey());
                double intensity = entry.getValue().getAsDouble();
                if (!Double.isFinite(intensity) || intensity < 0 || intensity > 1)
                  throw new IllegalArgumentException("Source intensity must be 0..1: " + id);
                entries.put(id, intensity);
              }
          }
        } catch (java.io.IOException e) {
          throw new IllegalStateException("Cannot read environmental source intensities", e);
        }
    next.replaceAll((trait, entries) -> Map.copyOf(entries));
    values = Map.copyOf(next);
  }
}
