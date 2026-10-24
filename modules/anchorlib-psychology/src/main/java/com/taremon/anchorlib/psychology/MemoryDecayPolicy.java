package com.taremon.anchorlib.psychology;

@FunctionalInterface
public interface MemoryDecayPolicy {
  double retained(long elapsed);

  static MemoryDecayPolicy exponential(long halfLife) {
    if (halfLife <= 0) throw new IllegalArgumentException("halfLife");
    return elapsed -> Math.pow(.5, Math.max(0, elapsed) / (double) halfLife);
  }
}
