package com.taremon.anchorlib.ai;

/** Four staggered samples without physical progress release a stale movement commitment. */
public final class MotionProgress {
  private double x, y, z;
  private int stalled;
  private boolean initialized;

  public void reset() {
    initialized = false;
    stalled = 0;
  }

  public boolean sample(double X, double Y, double Z, boolean travelling) {
    if (!travelling) {
      reset();
      return false;
    }
    double distance = initialized ? (X - x) * (X - x) + (Y - y) * (Y - y) + (Z - z) * (Z - z) : 1;
    x = X;
    y = Y;
    z = Z;
    initialized = true;
    stalled = distance < .0025 ? stalled + 1 : 0;
    if (stalled >= 4) {
      reset();
      return true;
    }
    return false;
  }
}
