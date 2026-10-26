package com.taremon.anchorlib.biology.ai;

import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.*;

/** Server-thread diagnostic snapshot. Suppliers must capture immutable decision values only.
 * No JSON object or tree is allocated until an inspector requests the trace. */
public final class DecisionTrace {
  private Supplier<JsonObject> source;
  private ArrayList<Consumer<JsonObject>> additions;
  private JsonObject materialized;

  public DecisionTrace(Supplier<JsonObject> source) { this.source = Objects.requireNonNull(source); }
  public DecisionTrace(JsonObject ready) { materialized = Objects.requireNonNull(ready); }
  public boolean materialized() { return materialized != null; }

  public void decorate(Consumer<JsonObject> addition) {
    if (materialized != null) addition.accept(materialized);
    else {
      if (additions == null) additions = new ArrayList<>(2);
      additions.add(addition);
    }
  }
  public void addProperty(String key, Number value) { decorate(j -> j.addProperty(key, value)); }
  public void addProperty(String key, String value) { decorate(j -> j.addProperty(key, value)); }
  public void addProperty(String key, Boolean value) { decorate(j -> j.addProperty(key, value)); }

  public JsonObject json() {
    if (materialized == null) {
      materialized = Objects.requireNonNull(source.get());
      source = null;
      if (additions != null) {
        for (var addition : additions) addition.accept(materialized);
        additions = null;
      }
    }
    return materialized;
  }
}
