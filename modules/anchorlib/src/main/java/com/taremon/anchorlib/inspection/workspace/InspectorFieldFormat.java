package com.taremon.anchorlib.inspection.workspace;

import com.google.gson.JsonElement;
import java.util.Locale;
import java.util.Set;

/** Presentation only; original typed values remain unchanged in the document. */
public final class InspectorFieldFormat {
  private InspectorFieldFormat() {}

  public static String value(String key, JsonElement value) {
    if (value == null || value.isJsonNull()) return "Unavailable";
    if (!value.isJsonPrimitive()) return value.toString();
    if (!value.getAsJsonPrimitive().isNumber()) return value.getAsString();
    String format =
        key.endsWith("/t")
            ? "%.6f"
            : key.endsWith("population")
                    || Set.of("Births", "Deaths", "Living organisms", "Eggs", "Chicks")
                        .contains(key)
                ? "%.0f"
                : "%.2f";
    return String.format(Locale.ROOT, format, value.getAsDouble());
  }
}
