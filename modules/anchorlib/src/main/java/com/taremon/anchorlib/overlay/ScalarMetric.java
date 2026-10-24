package com.taremon.anchorlib.overlay;

import java.util.Locale;
import java.util.Objects;
import java.util.function.ToIntFunction;

public record ScalarMetric<C>(
    String id,
    OverlayText label,
    double minimum,
    double maximum,
    Gradient gradient,
    AlphaCurve alpha,
    int decimals,
    OverlayText lowLabel,
    OverlayText highLabel,
    Provider<C> provider,
    Warmer<C> warmer,
    ToIntFunction<C> loaded,
    int precision)
    implements OverlayMetric<C> {
  @FunctionalInterface
  public interface Provider<C> {
    Value sample(C context, long key);
  }

  @FunctionalInterface
  public interface Warmer<C> {
    int warm(C context, int cursor);
  }

  public record Value(boolean available, double value) {
    public Value {
      if (available && !Double.isFinite(value))
        throw new IllegalArgumentException("Nonfinite available value");
    }

    public static Value present(double v) {
      return new Value(true, v);
    }

    public static Value missing() {
      return new Value(false, Double.NaN);
    }
  }

  public ScalarMetric(
      String id,
      OverlayText label,
      double minimum,
      double maximum,
      Gradient gradient,
      AlphaCurve alpha,
      int decimals,
      OverlayText lowLabel,
      OverlayText highLabel,
      Provider<C> provider,
      Warmer<C> warmer,
      ToIntFunction<C> loaded) {
    this(
        id, label, minimum, maximum, gradient, alpha, decimals, lowLabel, highLabel, provider,
        warmer, loaded, 8);
  }

  public ScalarMetric {
    if (precision != 8 && precision != 16) throw new IllegalArgumentException();
    if (!Double.isFinite(minimum)
        || !Double.isFinite(maximum)
        || minimum >= maximum
        || decimals < 0
        || decimals > 6) throw new IllegalArgumentException();
    Objects.requireNonNull(label);
    Objects.requireNonNull(provider);
    Objects.requireNonNull(warmer);
    Objects.requireNonNull(loaded);
    Objects.requireNonNull(gradient);
    Objects.requireNonNull(alpha);
    Objects.requireNonNull(lowLabel);
    Objects.requireNonNull(highLabel);
  }

  public Family family() {
    return Family.CELL_SCALAR;
  }

  public double normalized(double v) {
    return (v - minimum) / (maximum - minimum);
  }

  public int color(double real) {
    return gradient.color(normalized(real));
  }

  public int rgba(double real) {
    double n = normalized(real);
    return alpha.alpha(n) << 24 | gradient.color(n) & 0xffffff;
  }

  public int quantizedRgba(int value) {
    return alpha.alpha(value / (double) ((1 << precision) - 1)) << 24
        | gradient.color(value / (double) ((1 << precision) - 1)) & 0xffffff;
  }

  public String format(double v) {
    return Double.isFinite(v) ? String.format(Locale.ROOT, "%." + decimals + "f", v) : "—";
  }
}
