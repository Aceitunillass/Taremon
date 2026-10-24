package com.taremon.shores.inspection;

import com.google.gson.*;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.biology.EcosystemWater;
import com.taremon.anchorlib.biology.inspection.MindProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Real observations, not a second weather simulation or a forecast. */
public final class ClimateObservatory {
  public static final Set<String> SERIES =
      Set.of(
          "Temperature (°C)",
          "Temperature",
          "Light",
          "Salinity",
          "Oxygen",
          "Rain",
          "Cloudiness",
          "Tide level",
          "Water level (Y)");

  private static double waterAt(ServerLevel l, EcosystemData.Anchor a, long key) {
    var grid = a.grid(l.dimension().location().toString()).layout();
    double surface = a.environment(l).surface(key);
    if (!Double.isFinite(surface)) return Double.NaN;
    var actual =
        EcosystemWater.near(
            l,
            a,
            new Vec3(
                grid.minX(key) + grid.size() * .5,
                surface - .2,
                grid.minZ(key) + grid.size() * .5));
    return actual == null ? Double.NaN : actual.top();
  }

  private static double waterLevel(ServerLevel l, EcosystemData.Anchor a) {
    Long key = a.climateWaterKey;
    if (key != null) return waterAt(l, a, key);
    var keys =
        a.biology.cells().entrySet().stream()
            .filter(e -> e.getValue().aquatic && e.getValue().known)
            .map(Map.Entry::getKey)
            .sorted()
            .limit(32)
            .toList();
    for (long k : keys) {
      double y = waterAt(l, a, k);
      if (Double.isFinite(y)) {
        a.climateWaterKey = k;
        return y;
      }
    }
    return Double.NaN;
  }

  public static Map<String, Double> sample(
      ServerLevel l, EcosystemData.Anchor a, Map<String, Double> eco) {
    var values = new LinkedHashMap<String, Double>();
    for (String k : List.of("Temperature", "Light", "Salinity", "Oxygen"))
      if (eco.containsKey(k)) values.put(k, eco.get(k));
    if (eco.containsKey("Temperature"))
      values.put(
          "Temperature (°C)",
          com.taremon.anchorlib.environmentmodule.ocean.Seawater.celsius(eco.get("Temperature")));
    if (a.solar() != null) {
      var s = a.solar().state();
      values.put("Rain", s.rain());
      values.put("Cloudiness", s.cloudiness());
    }
    var env =
        com.taremon.anchorlib.environmentmodule.EnvironmentInspection.fields(
            l,
            a,
            a.grid(l.dimension().location().toString())
                .cellAt(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5));
    if (env.has("Tide level")) values.put("Tide level", env.get("Tide level").getAsDouble());
    double water = waterLevel(l, a);
    if (Double.isFinite(water)) values.put("Water level (Y)", water);
    return values;
  }

  public static JsonObject snapshot(
      ServerLevel l, EcosystemData.Anchor a, long window, List<String> selected) {
    var out = new JsonObject();
    var fields = new JsonObject();
    var clock = new JsonObject();
    if (a.solar() != null) {
      var s = a.solar().state();
      clock.addProperty("progress", s.dayProgress());
      clock.addProperty("phase", MindProvider.human(s.phase().name()));
      clock.addProperty(
          "time",
          String.format(
              Locale.ROOT,
              "%02d:%02d",
              (int) (s.dayProgress() * 24),
              (int) (s.dayProgress() * 1440) % 60));
      clock.addProperty("season", MindProvider.human(s.season().name()));
      clock.addProperty("date", s.day() + " / " + s.month() + " / " + s.year());
      fields.addProperty("Simulation", s.speed() == 0 ? "Paused / unloaded" : s.speed() + "x");
    } else {
      clock.addProperty("progress", 0);
      clock.addProperty("phase", "No Local Sun installed");
      clock.addProperty("time", "--:--");
      clock.addProperty("season", "Unavailable");
      clock.addProperty("date", "");
    }
    var latest = sample(l, a, ShoreObservations.metrics(l, a));
    latest.forEach(fields::addProperty);
    if (!latest.containsKey("Water level (Y)"))
      fields.addProperty("Water level (Y)", "Awaiting a loaded reference water surface");
    fields.addProperty("Coverage", "Anchor mean: temperature, light, salinity and oxygen");
    fields.addProperty("Records", "Observed history only; no forecast");
    if (a.climateWaterKey != null) {
      var grid = a.grid(l.dimension().location().toString()).layout();
      long key = a.climateWaterKey;
      fields.addProperty(
          "Water station X / Z",
          (grid.minX(key) + grid.size() * .5) + " / " + (grid.minZ(key) + grid.size() * .5));
    }
    out.add("fields", fields);
    out.add("observatory", clock);
    out.addProperty("dayLength", a.solar() == null ? 5600 : a.solar().dayLength());
    var ratios = new JsonArray();
    for (String k : SERIES)
      if (!k.equals("Water level (Y)") && !k.equals("Temperature (°C)") && fields.has(k))
        ratios.add(k);
    out.add("scoreFields", ratios);
    var charts = new JsonArray();
    var points = a.climateHistory.window(a.clock.now(), window, 96);
    var names = selected.stream().filter(SERIES::contains).limit(3).toList();
    if (names.isEmpty()) names = List.of("Temperature", "Rain", "Cloudiness");
    for (String key : names) {
      var row = new JsonObject();
      row.addProperty("name", key);
      var values = new JsonArray();
      for (var pt : points)
        if (pt.values().containsKey(key)) {
          var v = new JsonObject();
          v.addProperty("tick", pt.tick());
          v.addProperty("value", pt.values().get(key));
          values.add(v);
        }
      row.add("points", values);
      charts.add(row);
    }
    out.add("series", charts);
    out.addProperty("historySamples", points.size());
    return out;
  }

  private ClimateObservatory() {}
}
