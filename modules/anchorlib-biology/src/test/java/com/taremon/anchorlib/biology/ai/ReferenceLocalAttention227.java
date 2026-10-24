package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.DecisionBudget;
import java.util.*;
import java.util.function.*;

/** Shared bounded focal/rotating attention. Sensors supply biological modality and priorities. */
final class ReferenceLocalAttention227 {
  public static <T> List<T> select(
      Collection<T> input,
      UUID id,
      long now,
      ToIntFunction<T> priority,
      ToDoubleFunction<T> distance,
      Predicate<T> detectable) {
    record Sensed<T>(T value, int priority, double distance) {}
    var ranked = new ArrayList<Sensed<T>>(input.size());
    for (T value : input)
      ranked.add(new Sensed<>(value, priority.applyAsInt(value), distance.applyAsDouble(value)));
    ranked.sort(
        Comparator.comparingInt((Sensed<T> v) -> v.priority).thenComparingDouble(v -> v.distance));
    var candidates = new ArrayList<T>(ranked.size());
    for (var value : ranked) candidates.add(value.value);
    int budget = DecisionBudget.MAX_SENSOR_ENTITIES,
        focus = Math.min(candidates.size(), budget / 2),
        remaining = candidates.size() - focus;
    var result = new ArrayList<T>();
    for (int i = 0; i < focus; i++)
      if (detectable.test(candidates.get(i))) result.add(candidates.get(i));
    int offset = remaining == 0 ? 0 : Math.floorMod(id.hashCode() + (int) (now / 40), remaining);
    for (int i = 0; i < Math.min(budget - focus, remaining); i++) {
      T candidate = candidates.get(focus + (offset + i) % remaining);
      if (detectable.test(candidate)) result.add(candidate);
    }
    return List.copyOf(result);
  }

  private ReferenceLocalAttention227() {}
}
