package com.taremon.shores.biology;

/** Pure display policy; has no access to mutable ecological state. */
public final class BiomassVisibility {
  private BiomassVisibility() {}

  public enum Kind {
    PHYTO,
    ZOO,
    DETRITUS,
    DISSOLVED
  }

  /** Fixed optical bands prevent concentration noise from rebuilding identical geometry.
   * Thresholds are gameplay display choices in normalized resource units, not measured biology. */
  public static int band(Kind kind, double normalized) {
    if (!Double.isFinite(normalized) || kind == Kind.DISSOLVED) return 0;
    double threshold =
        switch (kind) {
          case PHYTO -> .90;
          case ZOO -> .85;
          case DETRITUS -> .75;
          default -> 1;
        };
    if (normalized <= threshold) return 0;
    return Math.min(
        8, 1 + (int) Math.floor((Math.min(1, normalized) - threshold) / (1 - threshold) * 7));
  }

  /** Schmitt band selection; concentration noise inside the deadband cannot toggle geometry. */
  public static int stableBand(Kind kind, double normalized, int previous) {
    int target = band(kind, normalized);
    if (previous < 0 || previous > 8 || !Double.isFinite(normalized) || kind == Kind.DISSOLVED)
      return target;
    double threshold =
        switch (kind) {
          case PHYTO -> .90;
          case ZOO -> .85;
          case DETRITUS -> .75;
          default -> 1;
        };
    double margin = (1 - threshold) / 56;
    if (target > previous && previous < 8) {
      double boundary = previous == 0 ? threshold : threshold + previous * (1 - threshold) / 7;
      if (normalized < boundary + margin && normalized < 1) return previous;
    }
    if (target < previous && previous > 0) {
      double boundary = threshold + (previous - 1) * (1 - threshold) / 7;
      if (normalized > boundary - margin) return previous;
    }
    return target;
  }

  public record Appearance(int phyto, int zoo, int detritus, int pigment) {
    public boolean suspended() {
      return phyto > 0 || zoo > 0 || detritus > 0;
    }
  }

  public static int count(Kind kind, int band) {
    return band == 0
        ? 0
        : switch (kind) {
          case PHYTO -> 1 + (band - 1) / 2;
          case ZOO -> 1 + (band - 1) / 3;
          case DETRITUS -> 1 + (band - 1) / 4;
          default -> 0;
        };
  }
}
