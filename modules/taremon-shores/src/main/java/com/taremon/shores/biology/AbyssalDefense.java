package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;

public final class AbyssalDefense {
  public static final int DURATION = 160, COOLDOWN = 480;
  public static final double COST = .015;
  private int remaining, cooldown;

  public boolean active() {
    return remaining > 0;
  }

  public int remaining() {
    return remaining;
  }

  public boolean trigger(boolean eligible, boolean wet, double reserve) {
    if (!eligible
        || !wet
        || active()
        || cooldown > 0
        || !Double.isFinite(reserve)
        || reserve < COST) return false;
    remaining = DURATION;
    cooldown = COOLDOWN;
    return true;
  }

  public void advance(int dt) {
    if (dt <= 0) return;
    remaining = Math.max(0, remaining - dt);
    cooldown = Math.max(0, cooldown - dt);
  }

  public void save(CompoundTag t) {
    t.putInt("AbyssalDefenseRemaining", remaining);
    t.putInt("AbyssalDefenseCooldown", cooldown);
  }

  public void load(CompoundTag t) {
    remaining = Math.max(0, Math.min(DURATION, t.getInt("AbyssalDefenseRemaining")));
    cooldown = Math.max(remaining, Math.min(COOLDOWN, t.getInt("AbyssalDefenseCooldown")));
  }
}
