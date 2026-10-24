package com.taremon.anchorlib.biology.reproduction;

import java.util.*;
import java.util.random.RandomGenerator;

/** Stable supplied order and zero probability for hard-invalid outcomes. */
public final class WeightedOutcome {
  public static <T> Optional<T> draw(
      Collection<T> order, Map<T, Double> weights, RandomGenerator random) {
    double total = 0;
    for (var key : order) total += weight(weights.getOrDefault(key, 0.));
    if (!(total > 0)) return Optional.empty();
    double draw = random.nextDouble() * total;
    for (var key : order) {
      double weight = weight(weights.getOrDefault(key, 0.));
      if (weight <= 0) continue;
      draw -= weight;
      if (draw < 0) return Optional.of(key);
    }
    throw new IllegalStateException("Weighted draw lost support");
  }

  private static double weight(double value) {
    return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
  }

  private WeightedOutcome() {}
}
