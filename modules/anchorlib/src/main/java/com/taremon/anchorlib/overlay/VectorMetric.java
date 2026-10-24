package com.taremon.anchorlib.overlay;

import java.util.function.ToIntFunction;
import java.util.Objects;

/** A generic directed cell value, with a scalar used only to color its arrow. */
public record VectorMetric<C>(
    String id,
    OverlayText label,
    Gradient gradient,
    Provider<C> provider,
    ScalarMetric.Warmer<C> warmer,
    ToIntFunction<C> loaded,
    ClockProvider<C> clock)
    implements OverlayMetric<C> {
  public record Value(boolean available, double x, double y, double z, double temperature) {
    public Value {
      if (available && !Double.isFinite(x + y + z + temperature))
        throw new IllegalArgumentException();
    }

    public static Value missing() {
      return new Value(false, 0, 0, 0, 0);
    }
  }

  public record Clock(double time, double speed) {
    public Clock {
      if (!Double.isFinite(time + speed) || time < 0 || speed < 0 || speed > 100)
        throw new IllegalArgumentException();
    }
  }

  @FunctionalInterface
  public interface Provider<C> {
    Value sample(C context, long key);
  }

  @FunctionalInterface
  public interface ClockProvider<C> {
    Clock sample(C context);
  }

  public VectorMetric {
    Objects.requireNonNull(label);
    Objects.requireNonNull(gradient);
    Objects.requireNonNull(provider);
    Objects.requireNonNull(warmer);
    Objects.requireNonNull(loaded);
    Objects.requireNonNull(clock);
  }

  public Family family() {
    return Family.CELL_VECTOR;
  }
}
