package com.taremon.anchorlib.time;

/** Fixed point: one unit is half a simulation tick. Never catches up unloaded time. */
public final class SimulationClock {
  public static final int[] RATES = {0, 1, 2, 4, 6};
  private int rate = 2, delta;
  private long units, lastWorld = Long.MIN_VALUE;

  public static int validRate(int value) {
    for (int r : RATES) if (r == value) return value;
    return 2;
  }

  public static int legacyRate(boolean hasRate, int value, boolean paused) {
    return hasRate ? validRate(value) : paused ? 0 : 2;
  }

  public int rate() {
    return rate;
  }

  public double speed() {
    return rate * .5;
  }

  public boolean paused() {
    return rate == 0;
  }

  public void rate(int value) {
    rate = validRate(value);
    if (rate == 0) delta = 0;
  }

  public long units() {
    return units;
  }

  public long now() {
    return units / 2;
  }

  public int deltaUnits() {
    return delta;
  }

  public double delta() {
    return delta * .5;
  }

  public void restore(int value, long time) {
    rate = validRate(value);
    units = Math.max(0, time);
    lastWorld = Long.MIN_VALUE;
    delta = 0;
  }

  public void advance(long worldTick, boolean active) {
    if (worldTick == lastWorld) return;
    lastWorld = worldTick;
    delta = active ? rate : 0;
    units += delta;
  }

  public long after(long duration) {
    return now() + Math.max(0, duration);
  }

  public boolean due(long deadline) {
    return now() >= deadline;
  }

  public long remaining(long deadline) {
    return Math.max(0, deadline - now());
  }

  /** Number of crossed boundaries; no modulo equality that can miss ticks at 2x/3x. */
  public static long intervals(long before, long after, long interval) {
    return Math.max(0, Math.floorDiv(after, interval) - Math.floorDiv(before, interval));
  }

  public static long coalesce(long deadline, long now, long interval) {
    return deadline > now
        ? deadline
        : deadline + (Math.floorDiv(now - deadline, interval) + 1) * interval;
  }

  public static int phase(java.util.UUID id, int interval) {
    return Math.floorMod(id.hashCode(), interval);
  }

  public static double approach(
      double current, double target, double rise, double fall, double periods) {
    double rate = target > current ? rise : fall;
    return Math.max(
        0, Math.min(1, target + (current - target) * Math.pow(1 - rate, Math.max(0, periods))));
  }
}
