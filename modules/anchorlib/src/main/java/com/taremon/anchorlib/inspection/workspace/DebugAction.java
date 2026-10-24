package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import java.util.function.*;
import com.google.gson.*;

/** Consumers register concrete capabilities; server rechecks availability and confirmation. */
public record DebugAction<C>(
    String id,
    String label,
    String category,
    Predicate<C> available,
    boolean confirmation,
    JsonObject parameters,
    BiFunction<C, JsonObject, String> execute) {
  public static <C> List<DebugAction<C>> available(List<DebugAction<C>> actions, C context) {
    return actions.stream().filter(a -> a.available.test(context)).toList();
  }

  public String run(C context, JsonObject args, boolean confirmed) {
    if (!available.test(context)) return "UNAVAILABLE";
    if (confirmation && !confirmed) return "CONFIRMATION_REQUIRED";
    return execute.apply(context, args);
  }

  public JsonObject inspect() {
    var o = new JsonObject();
    o.addProperty("id", id);
    o.addProperty("label", label);
    o.addProperty("category", category);
    o.addProperty("confirmation", confirmation);
    o.add("parameters", parameters);
    return o;
  }
}
