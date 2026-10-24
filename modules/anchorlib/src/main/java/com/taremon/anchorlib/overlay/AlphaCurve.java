package com.taremon.anchorlib.overlay;

/** Three linear opacity stops in presentation space. */
public record AlphaCurve(int low, int middle, int high, double point) {
  public AlphaCurve {
    if (low < 0
        || low > 255
        || middle < 0
        || middle > 255
        || high < 0
        || high > 255
        || !Double.isFinite(point)
        || point <= 0
        || point >= 1) throw new IllegalArgumentException();
  }

  public static AlphaCurve constant(int a) {
    return new AlphaCurve(a, a, a, .5);
  }

  public static AlphaCurve sequential(int a, int b) {
    return new AlphaCurve(a, (a + b) / 2, b, .5);
  }

  public int alpha(double value) {
    double v = Math.max(0, Math.min(1, value));
    return v <= point
        ? (int) Math.round(low + (middle - low) * v / point)
        : (int) Math.round(middle + (high - middle) * (v - point) / (1 - point));
  }
}
