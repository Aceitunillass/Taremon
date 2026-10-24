package com.taremon.anchorlib.environmentmodule.ocean;

import net.minecraft.nbt.CompoundTag;

/** Finite water inventories with explicitly accounted external salt sources. Concentration is owned by the existing Salinity scalar.
 * Water blocks are not created: rain/evaporation alter represented inventory, with explicit overflow export.
 */
public final class WaterInventory {
  public double pendingBiogenicSalt, biogenicSalt;

  public double queueBiogenicSalt(double s, double amount) {
    if (!initialized || referenceVolume <= 0 || !Double.isFinite(amount) || amount <= 0) return 0;
    double paid =
        Math.min(
            amount, Math.max(0, volume * (1 - Math.max(0, Math.min(1, s))) - pendingBiogenicSalt));
    pendingBiogenicSalt += paid;
    biogenicSalt += paid;
    return paid;
  }

  public double runoff;
  public double volume,
      referenceVolume,
      mineralSalt,
      groundwater,
      capacity,
      exportedSalt,
      importedSalt,
      waterInput,
      waterOutput;
  public int mineralMask;
  public double mineralExported;
  public boolean initialized;
  public Seawater.Kind kind;

  public double survey(double s, int water, double mineral, double poreCapacity) {
    capacity = Math.max(0, poreCapacity);
    if (!initialized) {
      initialized = true;
      volume = referenceVolume = water;
      mineralSalt = Math.max(0, mineral);
    } else if (water != referenceVolume) {
      double delta = water - referenceVolume;
      if (delta >= 0) {
        double old = volume;
        volume += delta;
        s = volume > 0 ? s * old / volume : s;
        waterInput += delta;
      } else {
        double removed = referenceVolume > 0 ? volume * (-delta) / referenceVolume : 0;
        exportedSalt += removed * s;
        waterOutput += removed;
        volume = Math.max(0, volume - removed);
      }
      referenceVolume = water;
    }
    kind = Seawater.classify(s, kind);
    return s;
  }

  public double survey(double s, int water, double mineral, double poreCapacity, int sourceMask) {
    boolean existed = initialized;
    double result = survey(s, water, mineral, poreCapacity);
    if (existed) {
      int old = Integer.bitCount(mineralMask),
          removed = Integer.bitCount(mineralMask & ~sourceMask),
          added = Integer.bitCount(sourceMask & ~mineralMask);
      if (old > 0 && removed > 0) {
        double removedStock = mineralSalt * removed / old;
        mineralSalt -= removedStock;
        mineralExported += removedStock;
      }
      if (added > 0) {
        int count = Integer.bitCount(sourceMask);
        mineralSalt += count > 0 ? mineral * added / count : 0;
      }
    }
    mineralMask = sourceMask;
    return result;
  }

  public double exchange(
      double s,
      double ticks,
      double rain,
      double sun,
      double temperature,
      boolean exposed,
      double contact) {
    return exchange(s, ticks, rain, sun, temperature, exposed, contact, .000015, 1);
  }

  /** Source strength/equilibrium belong to the consumer's simulation timescale; finite deposits
   * retain their previous ledger and rate. Never lower existing concentration to the source target. */
  public double exchange(
      double s,
      double ticks,
      double rain,
      double sun,
      double temperature,
      boolean exposed,
      double contact,
      double sourceRate,
      double sourceTarget) {
    if (!(ticks > 0)) return s;
    if (referenceVolume <= 0) {
      if (exposed) {
        double input = ticks * .00002 * rain * 9,
            stored = Math.min(input, Math.max(0, capacity - groundwater));
        groundwater += stored;
        runoff += input - stored;
        waterInput += input;
        capRunoff();
      }
      return s;
    }
    double salt = s * volume;
    if (pendingBiogenicSalt > 0) {
      double addition = Math.min(pendingBiogenicSalt, Math.max(0, volume - salt));
      salt += addition;
      pendingBiogenicSalt -= addition;
      importedSalt += addition;
    }
    if (exposed) {
      double input = ticks * .00002 * rain * 9;
      volume += input;
      waterInput += input;
      double evaporation =
          Math.min(
              Math.max(0, volume - Math.max(referenceVolume * .25, salt)),
              ticks * .000004 * Math.max(0, sun) * (.25 + .75 * temperature) * 9);
      volume -= evaporation;
      waterOutput += evaporation;
    }
    // A surveyed source block is a persistent external input, like thermal source blocks.
    // Legacy inventory-only callers (no source mask) retain their finite deposited salt ledger.
    boolean persistentSource = mineralMask != 0;
    double dissolved =
        Math.min(
            persistentSource ? Double.POSITIVE_INFINITY : mineralSalt,
            Math.min(
                Math.max(
                    0,
                    volume
                            * (persistentSource
                                ? (Double.isFinite(sourceTarget)
                                    ? Math.max(0, Math.min(1, sourceTarget))
                                    : 1)
                                : 1)
                        - salt),
                ticks
                    * (persistentSource && Double.isFinite(sourceRate)
                        ? Math.max(0, sourceRate)
                        : .000015)
                    * Math.max(0, contact)));
    if (!persistentSource) mineralSalt -= dissolved;
    salt += dissolved;
    importedSalt += dissolved;
    if (volume > referenceVolume * 2) {
      double export = volume - referenceVolume * 2;
      double exported = export * salt / volume;
      exportedSalt += exported;
      waterOutput += export;
      salt -= exported;
      volume -= export;
    }
    s = volume > 0 ? salt / volume : s;
    kind = Seawater.classify(s, kind);
    return s;
  }

  public double receiveFresh(double s, double amount) {
    if (!(amount > 0) || referenceVolume <= 0) return s;
    double salt = s * volume;
    volume += amount;
    waterInput += amount;
    double max = referenceVolume * 2;
    if (volume > max) {
      double overflow = volume - max;
      double out = salt * overflow / volume;
      exportedSalt += out;
      waterOutput += overflow;
      salt -= out;
      volume = max;
    }
    s = salt / volume;
    kind = Seawater.classify(s, kind);
    return s;
  }

  public double receiveRunoff(double amount) {
    if (!(amount > 0)) return 0;
    double stored = Math.min(amount, Math.max(0, capacity - groundwater));
    groundwater += stored;
    runoff += amount - stored;
    waterInput += amount;
    capRunoff();
    return amount;
  }

  private void capRunoff() {
    if (runoff > 9) {
      waterOutput += runoff - 9;
      runoff = 9;
    }
  }

  public double dischargeRunoff(double requested) {
    double q = Math.min(Math.max(0, requested), runoff);
    runoff -= q;
    waterOutput += q;
    return q;
  }

  public double discharge(double requested) {
    double amount = Math.min(Math.max(0, requested), groundwater);
    groundwater -= amount;
    waterOutput += amount;
    return amount;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putDouble("BiogenicPending", pendingBiogenicSalt);
    t.putDouble("BiogenicSalt", biogenicSalt);
    t.putBoolean("Initialized", initialized);
    t.putInt("MineralMask", mineralMask);
    t.putDouble("MineralExported", mineralExported);
    t.putDouble("Runoff", runoff);
    t.putDouble("Volume", volume);
    t.putDouble("Reference", referenceVolume);
    t.putDouble("Mineral", mineralSalt);
    t.putDouble("Groundwater", groundwater);
    t.putDouble("Capacity", capacity);
    t.putDouble("ExportedSalt", exportedSalt);
    t.putDouble("ImportedSalt", importedSalt);
    t.putDouble("WaterInput", waterInput);
    t.putDouble("WaterOutput", waterOutput);
    if (kind != null) t.putInt("Kind", kind.ordinal());
    return t;
  }

  public void load(CompoundTag t) {
    pendingBiogenicSalt = safe(t, "BiogenicPending");
    biogenicSalt = safe(t, "BiogenicSalt");
    initialized = t.getBoolean("Initialized");
    mineralMask = t.getInt("MineralMask") & 0x7ffffff;
    mineralExported = safe(t, "MineralExported");
    runoff = safe(t, "Runoff");
    volume = safe(t, "Volume");
    referenceVolume = safe(t, "Reference");
    mineralSalt = safe(t, "Mineral");
    groundwater = safe(t, "Groundwater");
    capacity = safe(t, "Capacity");
    exportedSalt = safe(t, "ExportedSalt");
    importedSalt = safe(t, "ImportedSalt");
    waterInput = safe(t, "WaterInput");
    waterOutput = safe(t, "WaterOutput");
    if (t.contains("Kind")) {
      int k = t.getInt("Kind");
      if (k >= 0 && k < Seawater.Kind.values().length) kind = Seawater.Kind.values()[k];
    }
  }

  private static double safe(CompoundTag t, String key) {
    double v = t.getDouble(key);
    return Double.isFinite(v) ? Math.max(0, v) : 0;
  }
}
