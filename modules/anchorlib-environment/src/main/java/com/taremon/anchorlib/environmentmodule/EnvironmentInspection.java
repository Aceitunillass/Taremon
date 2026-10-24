package com.taremon.anchorlib.environmentmodule;

import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.inspection.workspace.DebugAction;
import com.google.gson.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Generic Inspector/debug sections, consumed via the existing Core protocol. */
public final class EnvironmentInspection {
  private static DebugAction<EnvironmentAnchor> action(
      String id, String label, java.util.function.Consumer<EnvironmentAnchor> run) {
    return new DebugAction<>(
        id,
        label,
        "Environment",
        a -> true,
        false,
        new JsonObject(),
        (a, p) -> {
          run.accept(a);
          a.debugEnvironment().revision++;
          a.synchronizeVisuals();
          return "OK";
        });
  }

  public static List<DebugAction<EnvironmentAnchor>> actions() {
    var list = new ArrayList<DebugAction<EnvironmentAnchor>>();
    for (var w : DebugEnvironment.WeatherOverride.values())
      list.add(
          action(
              "weather_" + w.name(),
              "Weather: " + w,
              a ->
                  a.debugEnvironment()
                      .weather(
                          w,
                          a.clock().units(),
                          a.solar() == null ? 0 : a.solar().state().rainMoisture())));
    for (var t : DebugEnvironment.TideOverride.values())
      list.add(action("tide_" + t, "Tide: " + t, a -> a.debugEnvironment().tide = t));
    for (var w : DebugEnvironment.WaveOverride.values())
      list.add(action("waves_" + w, "Waves: " + w, a -> a.debugEnvironment().waves = w));
    for (var w : DebugEnvironment.WindOverride.values())
      list.add(action("wind_" + w, "AirFlow: " + w, a -> a.debugEnvironment().wind = w));
    for (double change : new double[] {-.10, 0, .10})
      list.add(
          action(
              "wind_strength_" + change,
              change == 0 ? "AirFlow strength RESET" : "AirFlow strength " + change,
              a ->
                  a.debugEnvironment().windAdjustment =
                      change == 0
                          ? 0
                          : Math.max(
                              -1, Math.min(1, a.debugEnvironment().windAdjustment + change))));
    list.add(
        action(
            "thermal_flow",
            "Thermal flow ON/OFF",
            a -> a.debugEnvironment().thermalFlow = !a.debugEnvironment().thermalFlow));
    list.add(
        action(
            "mini_lightning",
            "SPAWN MINI LIGHTNING",
            a -> a.debugEnvironment().forcedLightning = a.clock().now()));
    for (double factor : new double[] {.75, .90, 1, 1.10, 1.25})
      list.add(
          action(
              "light_" + factor,
              "Light ×" + factor,
              a ->
                  a.debugEnvironment()
                      .light(factor == 1 ? 1 : a.debugEnvironment().lightMultiplier * factor)));
    for (double offset : new double[] {-.10, -.05, 0, .05, .10})
      list.add(
          action(
              "temperature_" + offset,
              "Temperature " + offset,
              a ->
                  a.debugEnvironment()
                      .temperature(
                          offset == 0 ? 0 : a.debugEnvironment().temperatureOffset + offset)));
    list.add(
        action(
            "environment_reset", "RESET ENVIRONMENT OVERRIDES", a -> a.debugEnvironment().reset()));
    return list;
  }

  public static JsonObject fields(ServerLevel l, EnvironmentAnchor a, long key) {
    var out = new JsonObject();
    var env = a.environment(l);
    out.addProperty(
        "Tidal Moon salinity and currents",
        a.oceanEnabled() ? "Active" : "Inactive: requires Tidal Moon");
    out.add("Grid work", env.workDiagnostics());
    out.addProperty("Overlay bytes sent", com.taremon.anchorlib.overlay.OverlayNetwork.bytesSent);
    out.addProperty("Grid cell size", env.grid().layout().size());
    out.addProperty("Environmental work/tick", env.processedThisTick());
    out.addProperty("Environmental sweeps", env.completedCycles());
    out.addProperty("Weather override", a.debugEnvironment().weather.name());
    out.addProperty("Thermal flow", a.debugEnvironment().thermalFlow);
    if (a.solar() != null) {
      var state = a.solar().state();
      out.addProperty("Year", state.year());
      out.addProperty("Month", state.month());
      out.addProperty("Day", state.day());
      out.addProperty(
          "Local Time",
          String.format(
              Locale.ROOT,
              "%02d:%02d",
              (int) (state.dayProgress() * 24),
              (int) (state.dayProgress() * 1440) % 60));
      out.addProperty("Season", state.season().name());
      out.addProperty("Circadian Phase", state.phase().name());
      out.addProperty("Cloudiness", state.cloudiness());
      out.addProperty("Rain Intensity", state.rain());
      out.addProperty(
          "Weather",
          state.rain() > .8 && state.cloudiness() > .85
              ? "STORM"
              : state.rain() > .01 ? "RAIN" : state.cloudiness() > .5 ? "CLOUDY" : "CLEAR");
      var profile = LocalSunData.get(l).forAnchor(l, a);
      if (profile != null) {
        var orbit = LocalSunData.get(l).orbital(profile.sunPosition());
        out.addProperty("Moon installed", orbit.installed);
        out.addProperty("Moon phase", OrbitalState.angle(state.simulationTicks()));
        double angle =
            switch (a.debugEnvironment().tide) {
              case HIGH -> 0;
              case LOW -> Math.PI / 2;
              case FLOOD -> 3 * Math.PI / 4;
              case EBB -> Math.PI / 4;
              default -> OrbitalState.angle(state.simulationTicks());
            };
        double fade = orbit.fade(state.simulationTicks()),
            tide = (.5 + .5 * Math.cos(2 * angle)) * fade;
        out.addProperty("Tide level", tide);
        out.addProperty("Tide visual level", Math.round(tide * 8) / 8.);
        out.addProperty("Tide velocity", -Math.sin(2 * angle) * fade);
        out.addProperty("Moon fade", orbit.fade(state.simulationTicks()));
      }
    }
    if (env.grid().containsCell(key)) {
      var c = env.cached(key);
      if (c.temperature().available()) out.addProperty("temperature", c.temperature().value());
      if (c.moisture().available()) out.addProperty("moisture", c.moisture().value());
      out.addProperty("Medium", c.medium().name());
      out.add("thermal", env.thermalDiagnostics(key));
      var air = c.airFlow();
      var water = c.fluidFlow();
      out.add("AirFlow", vector(air));
      out.add("FluidFlow", vector(water));
      double salinity = env.salinity(key);
      if (Double.isFinite(salinity)) {
        out.addProperty("Salinity", salinity);
        out.addProperty("Salinity g/kg (model)", salinity * 70);
        out.addProperty("Water class", env.waterKind(key).name());
        out.addProperty("Ocean connected / tidal", env.tidal(key));
        double gx = gradient(env, key, 0, salinity),
            gy = gradient(env, key, 1, salinity),
            gz = gradient(env, key, 2, salinity);
        out.addProperty("Salinity gradient / block", Math.sqrt(gx * gx + gy * gy + gz * gz));
        out.addProperty("Salinity gradient direction", direction(gx, gy, gz));
        out.addProperty("Water current direction", direction(water.x(), water.y(), water.z()));
        out.addProperty(
            "Water current strength",
            water.strength() < .005 ? "Low" : water.strength() < .025 ? "Medium" : "High");
      }
    }
    return out;
  }

  private static double gradient(MarineEnvironment e, long key, int axis, double center) {
    double lo = e.salinity(com.taremon.anchorlib.environment.CellKey3D.neighbor(key, axis, -1)),
        hi = e.salinity(com.taremon.anchorlib.environment.CellKey3D.neighbor(key, axis, 1));
    if (Double.isFinite(lo) && Double.isFinite(hi)) return (hi - lo) / 6.;
    if (Double.isFinite(hi)) return (hi - center) / 3.;
    return Double.isFinite(lo) ? (center - lo) / 3. : 0;
  }

  private static String direction(double x, double y, double z) {
    double ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
    if (Math.max(ax, Math.max(ay, az)) < 1e-8) return "Still";
    return ay >= ax && ay >= az
        ? (y > 0 ? "Up" : "Down")
        : ax >= az ? (x > 0 ? "East" : "West") : (z > 0 ? "South" : "North");
  }

  private static JsonObject vector(com.taremon.anchorlib.environment.FlowVector v) {
    var o = new JsonObject();
    o.addProperty("x", v.x());
    o.addProperty("y", v.y());
    o.addProperty("z", v.z());
    o.addProperty("strength", v.strength());
    o.addProperty("thermalY", v.y());
    return o;
  }

  private EnvironmentInspection() {}
}
