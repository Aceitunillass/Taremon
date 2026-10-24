package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.DecisionBudget;
import java.util.*;
import java.util.function.*;

/** Shared bounded focal/rotating attention. Sensors supply biological modality and priorities. */
public final class LocalAttention {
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
    int budget = DecisionBudget.MAX_SENSOR_ENTITIES,
        focus = Math.min(ranked.size(), budget / 2),
        remaining = ranked.size() - focus;
    var result = new ArrayList<T>();
    for (int i = 0; i < focus; i++)
      if (detectable.test(ranked.get(i).value())) result.add(ranked.get(i).value());
    int offset = remaining == 0 ? 0 : Math.floorMod(id.hashCode() + (int) (now / 40), remaining);
    for (int i = 0; i < Math.min(budget - focus, remaining); i++) {
      T candidate = ranked.get(focus + (offset + i) % remaining).value();
      if (detectable.test(candidate)) result.add(candidate);
    }
    return List.copyOf(result);
  }

  private LocalAttention() {}
}
