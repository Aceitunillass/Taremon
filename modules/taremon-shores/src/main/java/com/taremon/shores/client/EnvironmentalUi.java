package com.taremon.shores.client;

import com.google.gson.*;
import java.util.*;

public final class EnvironmentalUi {
  private EnvironmentalUi() {}

  public static boolean drawBiomassBar(
      net.minecraft.client.gui.GuiGraphics g,
      net.minecraft.client.gui.Font font,
      String text,
      int x,
      int y,
      int width,
      int color) {
    if (!text.startsWith("Biomass ") || !text.endsWith("%")) return false;
    int colon = text.lastIndexOf(": ");
    if (colon < 0) return false;
    double value;
    try {
      value = Double.parseDouble(text.substring(colon + 2, text.length() - 1)) / 100;
    } catch (NumberFormatException e) {
      return false;
    }
    int w = Math.max(0, Math.min(210, width));
    g.drawString(font, font.plainSubstrByWidth(text, width), x, y, color, false);
    g.fill(x, y + 9, x + w, y + 11, 0xff3a4b50);
    g.fill(
        x,
        y + 9,
        x + (int) Math.round(w * com.taremon.shores.biology.CellResources.clamp(value)),
        y + 11,
        0xff78bda1);
    return true;
  }

  public static String format(JsonObject data, String key) {
    return !data.has(key) || data.get(key).isJsonNull()
        ? "—"
        : com.taremon.anchorlib.stats.Normalized.format(data.get(key).getAsDouble());
  }

  public static void append(List<String> lines, JsonObject holder) {
    if (!holder.has("environment")) return;
    var d = holder.getAsJsonObject("environment");
    lines.add("Moisture: " + format(d, "moisture"));
    lines.add("Temperature: " + format(d, "temperature"));
    lines.add("Depth: " + format(d, "depth"));
    lines.add("Light: " + format(d, "light"));
    lines.add("μαροφυγνα / marofygna: " + format(d, "marofygna"));
    lines.add("μαροπυνμα / maropynma: " + format(d, "maropynma"));
    lines.add("παροσυνφα / parosynfa: " + format(d, "parosynfa"));
    for (String key :
        List.of(
            "salinity",
            "phytoplankton",
            "zooplankton",
            "zooCondition",
            "detritus",
            "abiotic",
            "macroalgae",
            "coral"))
      lines.add(
          key
              + ": "
              + (!d.has(key) || d.get(key).isJsonNull()
                  ? "UNAVAILABLE"
                  : String.format(Locale.ROOT, "%.3f", d.get(key).getAsDouble())));
    for (String key : List.of("phytoBehavior", "zooBehavior"))
      if (d.has(key) && d.get(key).isJsonObject()) {
        var b = d.getAsJsonObject(key);
        lines.add(key + ": " + b.get("state").getAsString());
        lines.add(
            "  Hunger "
                + format(b, "hunger")
                + " | Energy "
                + format(b, "energy")
                + " | Happiness "
                + format(b, "happiness"));
        lines.add("  Predation pressure: " + format(b, "predationPressure"));
      }
    if (d.has("biomassProgress")) {
      var progress = d.getAsJsonObject("biomassProgress");
      for (var e : progress.entrySet())
        lines.add(
            "Biomass "
                + e.getKey()
                + ": "
                + String.format(Locale.ROOT, "%.1f%%", e.getValue().getAsDouble() * 100));
    }
    lines.add("Oxygen: " + format(d, "oxygen"));
    if (holder.has("hypoxiaStress"))
      lines.add(
          "Hypoxia stress: "
              + String.format(Locale.ROOT, "%.1f", holder.get("hypoxiaStress").getAsDouble()));
    lines.add(
        "Cell center Y: " + String.format(Locale.ROOT, "%.2f", d.get("cellCenterY").getAsDouble()));
    lines.add("Target below / substrate: " + d.get("substrate").getAsString());
  }
}
