package com.taremon.shores.inspection;

import com.taremon.shores.ecology.EcosystemData;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;

/** Only the lexical Anchor overview; never spans a tick, consumer, request, or ecology mutation. */
final class IntensiveStatisticsOperation implements AutoCloseable {
  private record Cached(long revision, double[] values) {}

  private static final ThreadLocal<IntensiveStatisticsOperation> ACTIVE = new ThreadLocal<>();
  private final IntensiveStatisticsOperation previous;
  private final EcosystemData.Anchor anchor;
  private final ServerLevel level;
  private final Map<String, Cached> values = new HashMap<>();

  IntensiveStatisticsOperation(ServerLevel level, EcosystemData.Anchor anchor) {
    previous = ACTIVE.get();
    this.level = level;
    this.anchor = anchor;
    ACTIVE.set(this);
  }

  private static long revision(ServerLevel level, EcosystemData.Anchor a, String metric) {
    return metric.equals("Light") || metric.equals("Depth") || metric.equals("Depth-Light")
        ? a.environment(level).waterSurfaceRevision()
        : 0;
  }

  static double[] sample(
      ServerLevel level, EcosystemData.Anchor a, String metric, Supplier<double[]> calculate) {
    var operation = ACTIVE.get();
    if (operation == null || operation.level != level || operation.anchor != a)
      return calculate.get();
    long before = revision(level, a, metric);
    var old = operation.values.get(metric);
    if (old != null && old.revision == before)
      return old.values == null ? null : old.values.clone();
    var result = calculate.get();
    if (before == revision(level, a, metric))
      operation.values.put(metric, new Cached(before, result == null ? null : result.clone()));
    return result;
  }

  public void close() {
    if (previous == null) ACTIVE.remove();
    else ACTIVE.set(previous);
  }
}
