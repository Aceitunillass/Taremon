package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.nbt.CompoundTag;

/** No independent tick. Orbital phase and exact tide phase derive from the existing clock. */
public final class OrbitalState {
  public static final int PERIOD = 5800, FADE_TICKS = 160;
  public boolean installed;

  /** 0 AUTO connected ocean, 1 authored marine basin, 2 continental. */
  public int basinOrigin;

  private double initial;
  private long changed;

  public double fade(double now) {
    double f = SolarClimate.unit((now - changed) / FADE_TICKS);
    return initial + ((installed ? 1 : 0) - initial) * SolarClimate.smooth(f);
  }

  public void install(boolean value, long ticks) {
    if (value == installed) return;
    initial = fade(ticks);
    changed = ticks;
    installed = value;
  }

  public static double angle(double ticks) {
    return ticks / PERIOD * Math.PI * 2;
  }

  public static double level(double ticks) {
    return .5 + .5 * Math.cos(2 * angle(ticks));
  }

  public static double velocity(double ticks) {
    return -Math.sin(2 * angle(ticks));
  }

  public static double visualLevel(double ticks) {
    return Math.round(level(ticks) * 8) / 8.;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putBoolean("Installed", installed);
    t.putInt("BasinOrigin", basinOrigin);
    t.putDouble("InitialFade", initial);
    t.putLong("ChangedTicks", changed);
    return t;
  }

  public static OrbitalState load(CompoundTag t) {
    var s = new OrbitalState();
    s.installed = t.getBoolean("Installed");
    s.basinOrigin = Math.max(0, Math.min(2, t.getInt("BasinOrigin")));
    s.initial = SolarClimate.unit(t.getDouble("InitialFade"));
    s.changed = Math.max(0, t.getLong("ChangedTicks"));
    return s;
  }
}
