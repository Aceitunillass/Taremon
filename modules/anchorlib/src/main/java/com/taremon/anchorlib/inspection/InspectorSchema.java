package com.taremon.anchorlib.inspection;

import java.util.*;
import com.google.gson.JsonObject;
import com.taremon.anchorlib.stats.Normalized;

/** Only semantic bounded fields are registered; physical/count fields stay in native units. */
public final class InspectorSchema {
  private final Map<String, Double> scores = new LinkedHashMap<>();

  public InspectorSchema score(String name, double maximum) {
    if (maximum <= 0) throw new IllegalArgumentException();
    scores.put(name, maximum);
    return this;
  }

  public String format(JsonObject values, String key) {
    if (!values.has(key) || values.get(key).isJsonNull()) return "—";
    Double maximum = scores.get(key);
    return maximum == null
        ? values.get(key).getAsString()
        : Normalized.format(Normalized.score(values.get(key).getAsDouble(), maximum));
  }

  public boolean score(String key) {
    return scores.containsKey(key);
  }
}
