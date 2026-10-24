package com.taremon.anchorlib.overlay;

/** The two supported continuous color projections; no value calculation. */
public record Gradient(
    Kind kind, int low, int neutral, int high, double neutralPoint, int missing) {
  public enum Kind {
    SEQUENTIAL,
    DIVERGING,
    DIVERGING_CONTRAST
  }

  public Gradient {
    if (kind != Kind.SEQUENTIAL
        && (!Double.isFinite(neutralPoint) || neutralPoint <= 0 || neutralPoint >= 1))
      throw new IllegalArgumentException("Interior neutral point required");
  }

  public static Gradient sequential(int low, int high) {
    return new Gradient(Kind.SEQUENTIAL, low, 0, high, .5, 0xff858b91);
  }

  public static Gradient diverging(int low, int neutral, int high, double point) {
    return new Gradient(Kind.DIVERGING, low, neutral, high, point, 0xff858b91);
  }

  public static Gradient divergingContrast(int low, int neutral, int high, double point) {
    return new Gradient(Kind.DIVERGING_CONTRAST, low, neutral, high, point, 0xff858b91);
  }

  public int color(double value) {
    if (!Double.isFinite(value)) return missing;
    double v = Math.max(0, Math.min(1, value));
    if (kind == Kind.DIVERGING_CONTRAST) {
      double distance =
          v <= neutralPoint
              ? (neutralPoint - v) / neutralPoint
              : (v - neutralPoint) / (1 - neutralPoint);
      double contrast = -Math.expm1(-8 * distance) / -Math.expm1(-8);
      return v <= neutralPoint ? mix(neutral, low, contrast) : mix(neutral, high, contrast);
    }
    return kind == Kind.SEQUENTIAL
        ? mix(low, high, v)
        : v <= neutralPoint
            ? mix(low, neutral, v / neutralPoint)
            : mix(neutral, high, (v - neutralPoint) / (1 - neutralPoint));
  }

  private static int mix(int a, int b, double t) {
    int r = (int) Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t),
        g = (int) Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t),
        bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
    return 0xff000000 | r << 16 | g << 8 | bl;
  }
}
