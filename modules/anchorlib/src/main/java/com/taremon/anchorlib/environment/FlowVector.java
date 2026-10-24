package com.taremon.anchorlib.environment;

public record FlowVector(double x, double y, double z) {
  public static final FlowVector ZERO = new FlowVector(0, 0, 0);

  public FlowVector {
    if (!Double.isFinite(x + y + z)) throw new IllegalArgumentException("Non-finite flow");
  }

  public double strength() {
    return Math.sqrt(x * x + y * y + z * z);
  }
}
