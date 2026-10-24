package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** One owner's persistent claim. Pressure is a bounded falloff, never summed anonymously. */
public final class TerritoryDescriptor {
  public final UUID owner;
  public double x, y, z, strength, radius = 6, falloff = 2, commitment, broodRisk;

  public TerritoryDescriptor(UUID owner) {
    this.owner = owner;
  }

  public double pressure(double px, double py, double pz) {
    double d = Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
    return radius > 0 && d < radius
        ? unit(strength) * Math.pow(1 - d / radius, Math.max(1, Math.min(4, falloff)))
        : 0;
  }

  private static double unit(double v) {
    return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
  }

  public TerritoryDescriptor copy() {
    var d = new TerritoryDescriptor(owner);
    d.x = x;
    d.y = y;
    d.z = z;
    d.strength = strength;
    d.radius = radius;
    d.falloff = falloff;
    d.commitment = commitment;
    d.broodRisk = broodRisk;
    return d;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putUUID("Owner", owner);
    t.putDouble("X", x);
    t.putDouble("Y", y);
    t.putDouble("Z", z);
    t.putDouble("Strength", unit(strength));
    t.putDouble("Radius", radius);
    t.putDouble("Falloff", falloff);
    t.putDouble("Commitment", unit(commitment));
    t.putDouble("BroodRisk", unit(broodRisk));
    return t;
  }

  public static TerritoryDescriptor load(CompoundTag t) {
    var d = new TerritoryDescriptor(t.getUUID("Owner"));
    d.x = t.getDouble("X");
    d.y = t.getDouble("Y");
    d.z = t.getDouble("Z");
    if (!Double.isFinite(d.x + d.y + d.z)) d.x = d.y = d.z = 0;
    d.strength = unit(t.getDouble("Strength"));
    d.radius =
        Double.isFinite(t.getDouble("Radius"))
            ? Math.max(0, Math.min(12, t.getDouble("Radius")))
            : 0;
    d.falloff =
        Double.isFinite(t.getDouble("Falloff"))
            ? Math.max(1, Math.min(4, t.getDouble("Falloff")))
            : 2;
    d.commitment = unit(t.getDouble("Commitment"));
    d.broodRisk = unit(t.getDouble("BroodRisk"));
    return d;
  }
}
