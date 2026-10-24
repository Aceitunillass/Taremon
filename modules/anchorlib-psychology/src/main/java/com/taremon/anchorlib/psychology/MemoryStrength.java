package com.taremon.anchorlib.psychology;

public record MemoryStrength(double value) {
  public MemoryStrength {
    value = Double.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0;
  }
}
