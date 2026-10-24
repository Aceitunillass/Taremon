package com.taremon.anchorlib.time;

/** Loaded exposure to an Anchor clock. Own epoch makes transfers/debug pause jump-free. */
public final class SimulationTime {
  private long units, previous;
  private int ticks;

  public long units() {
    return units;
  }

  public long now() {
    return units / 2;
  }

  public int ticks() {
    return ticks;
  }

  public void restore(long value) {
    units = Math.max(0, value);
    previous = now();
    ticks = 0;
  }

  public int advance(int halfTicks) {
    previous = now();
    units += Math.max(0, Math.min(6, halfTicks));
    ticks = (int) (now() - previous);
    return ticks;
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

  public long crossed(long interval) {
    return SimulationClock.intervals(previous, now(), interval);
  }
}
