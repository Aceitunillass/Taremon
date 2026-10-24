package com.taremon.shores.guide;

import com.google.gson.*;
import java.util.Optional;

/** Validated wire input only. Invalid JSON cannot reach world queries or article construction. */
public record GuideQuery(String key, boolean open, boolean habitat, double x, double y, double z) {
  public static Optional<GuideQuery> decode(String json) {
    if (json == null || json.length() > 2048) return Optional.empty();
    try {
      var root = JsonParser.parseString(json);
      if (!root.isJsonObject()) return Optional.empty();
      var q = root.getAsJsonObject();
      if (q.has("kind") && !string(q.get("kind"))) return Optional.empty();
      boolean habitat = q.has("kind") && q.get("kind").getAsString().equals("habitat");
      if (habitat) {
        for (String axis : new String[]{"x", "y", "z"})
          if (!q.has(axis) || !q.get(axis).isJsonPrimitive()
              || !q.getAsJsonPrimitive(axis).isNumber()
              || !Double.isFinite(q.get(axis).getAsDouble())) return Optional.empty();
        return Optional.of(new GuideQuery("",false,true,q.get("x").getAsDouble(),
            q.get("y").getAsDouble(),q.get("z").getAsDouble()));
      }
      if (q.has("key") && !string(q.get("key"))) return Optional.empty();
      String key = q.has("key") ? q.get("key").getAsString() : "";
      if (key.length()>96 || q.has("open") && (!q.get("open").isJsonPrimitive()
          || !q.getAsJsonPrimitive("open").isBoolean())) return Optional.empty();
      return Optional.of(new GuideQuery(key,q.has("open")&&q.get("open").getAsBoolean(),
          false,0,0,0));
    } catch (JsonParseException | IllegalStateException | NumberFormatException badInput) {
      return Optional.empty();
    }
  }
  private static boolean string(JsonElement value) {
    return value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
  }
  public JsonObject coordinates() {
    var q=new JsonObject();q.addProperty("x",x);q.addProperty("y",y);q.addProperty("z",z);return q;
  }
}
