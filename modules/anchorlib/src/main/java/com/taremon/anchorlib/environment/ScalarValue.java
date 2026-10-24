package com.taremon.anchorlib.environment;

/** A missing value is explicit, never an ecological zero. Immutable and safe to cache. */
public record ScalarValue(Availability availability, double value) {
  public enum Availability {
    AVAILABLE,
    UNAVAILABLE
  }

  public static final ScalarValue UNAVAILABLE =
      new ScalarValue(Availability.UNAVAILABLE, Double.NaN);

  public ScalarValue {
    java.util.Objects.requireNonNull(availability);
    if (availability == Availability.AVAILABLE) {
      if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite scalar");
      value = Math.max(0, Math.min(1, value));
    } else value = Double.NaN;
  }

  public static ScalarValue available(double value) {
    return new ScalarValue(Availability.AVAILABLE, value);
  }

  public boolean available() {
    return availability == Availability.AVAILABLE;
  }
}
