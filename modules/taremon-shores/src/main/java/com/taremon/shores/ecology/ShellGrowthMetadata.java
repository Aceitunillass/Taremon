package com.taremon.shores.ecology;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Canonical save-compatible shell metadata. Client and server share only immutable values. */
public record ShellGrowthMetadata(int count, int cycles, int juvenileLimit, ShellFit fit) {
  private static final ConcurrentMap<String, ShellGrowthMetadata> CACHE = new ConcurrentHashMap<>();

  public static ShellGrowthMetadata of(String kind) {
    return CACHE.computeIfAbsent(kind, ShellGrowthMetadata::load);
  }

  private static ShellGrowthMetadata load(String kind) {
    try (var in =
        ShellGrowthMetadata.class.getResourceAsStream(
            "/assets/taremon_shores/shell_growth/" + kind + ".json")) {
      var d =
          JsonParser.parseReader(
                  new InputStreamReader(
                      Objects.requireNonNull(in), java.nio.charset.StandardCharsets.UTF_8))
              .getAsJsonObject();
      int count = d.get("count").getAsInt();
      var f = d.getAsJsonObject("hermit_fit");
      var fit =
          new ShellFit(
              f.get("room").getAsBoolean(),
              f.get("entry").getAsBoolean(),
              f.get("minimum_step").getAsInt(),
              f.get("flip_x").getAsInt(),
              f.get("reason").getAsString());
      return new ShellGrowthMetadata(
          count,
          d.has("growth_cycles") ? d.get("growth_cycles").getAsInt() : count,
          d.has("juvenile_count") ? d.get("juvenile_count").getAsInt() : count,
          fit);
    } catch (Exception ex) {
      throw new IllegalStateException("Missing or invalid shell growth geometry: " + kind, ex);
    }
  }
}
