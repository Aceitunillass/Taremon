package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;

/** One aggregate entry, never one Entity per fertilized microscopic egg. */
public final class BivalveEggBiomass {
  public final BroodRecord brood;
  public final long cell;
  public final double x, y, z;

  public BivalveEggBiomass(BroodRecord brood, long cell, double x, double y, double z) {
    if (brood.kind != BroodRecord.Kind.BIVALVE) throw new IllegalArgumentException();
    this.brood = brood;
    this.cell = cell;
    this.x = x;
    this.y = y;
    this.z = z;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.put("Brood", brood.save());
    t.putLong("Cell", cell);
    t.putDouble("X", x);
    t.putDouble("Y", y);
    t.putDouble("Z", z);
    return t;
  }

  public static BivalveEggBiomass load(CompoundTag t, long units) {
    var b = BroodRecord.load(t.getCompound("Brood"));
    b.lastUnits = units;
    return new BivalveEggBiomass(
        b, t.getLong("Cell"), t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
  }
}
