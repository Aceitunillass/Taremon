package com.taremon.anchorlib.biology.organism;

import net.minecraft.nbt.CompoundTag;
import com.google.gson.JsonObject;

/** Per-organism water balance. All durations are simulation ticks, never scan counts. */
public final class HydrationState {
  public static final double DAYS_TO_EMPTY = 4, DRINK_PER_TICK = .004, FOOD_WATER_PER_MASS = .35;
  public double water = 1, emptyTicks, exposedEmptyTicks;

  public double thirst() {
    return 1 - water;
  }

  public double drink(double ticks) {
    return gain(Math.max(0, ticks) * DRINK_PER_TICK);
  }

  public double food(double consumedMass) {
    return gain(Math.max(0, consumedMass) * FOOD_WATER_PER_MASS);
  }

  private double gain(double amount) {
    double actual = Math.min(1 - water, Double.isFinite(amount) ? Math.max(0, amount) : 0);
    water += actual;
    if (water > 0) {
      emptyTicks = exposedEmptyTicks = 0;
    }
    return actual;
  }

  /** Damage requires both prolonged emptiness and a quarter day of hot/direct-lit exposure. */
  public double advance(
      WaterRequirement requirement,
      double dt,
      double dayLength,
      double heat,
      double directLight,
      boolean active) {
    if (!requirement.needsDrinking() || !active || !(dt > 0)) return 0;
    double day = Math.max(1, dayLength), hot = unit((heat - .5) * 2), lit = unit(directLight);
    double drain = dt * (1 + hot + lit) / (day * DAYS_TO_EMPTY),
        wetTicks = drain > 0 ? Math.min(dt, water / drain * dt) : dt;
    water = Math.max(0, water - drain);
    if (water > 0) {
      emptyTicks = exposedEmptyTicks = 0;
      return 0;
    }
    double dry = Math.max(0, dt - wetTicks), oldEmpty = emptyTicks, oldExposure = exposedEmptyTicks;
    emptyTicks += dry;
    boolean exposed = heat >= .65 || directLight >= .55;
    if (exposed) exposedEmptyTicks += dry;
    double limit = day * .25,
        eligible = Math.max(0, Math.min(emptyTicks - limit, exposedEmptyTicks - limit));
    double previous = Math.max(0, Math.min(oldEmpty - limit, oldExposure - limit));
    return exposed ? Math.max(0, eligible - previous) * 2 / limit : 0;
  }

  public void save(CompoundTag parent) {
    var t = new CompoundTag();
    t.putDouble("Water", water);
    t.putDouble("EmptyTicks", emptyTicks);
    t.putDouble("ExposedEmptyTicks", exposedEmptyTicks);
    parent.put("Hydration", t);
  }

  public void load(CompoundTag parent) {
    if (!parent.contains("Hydration")) {
      water = 1;
      emptyTicks = exposedEmptyTicks = 0;
      return;
    }
    var t = parent.getCompound("Hydration");
    water = unit(t.getDouble("Water"));
    emptyTicks = safe(t.getDouble("EmptyTicks"));
    exposedEmptyTicks = Math.min(emptyTicks, safe(t.getDouble("ExposedEmptyTicks")));
  }

  public JsonObject inspect() {
    var j = new JsonObject();
    j.addProperty("water", water);
    j.addProperty("thirst", thirst());
    j.addProperty("emptySimulationTicks", emptyTicks);
    j.addProperty("hotOrLitEmptyTicks", exposedEmptyTicks);
    return j;
  }

  private static double unit(double v) {
    return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
  }

  private static double safe(double v) {
    return Double.isFinite(v) ? Math.max(0, v) : 0;
  }
}
