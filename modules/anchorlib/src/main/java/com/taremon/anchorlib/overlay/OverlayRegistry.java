package com.taremon.anchorlib.overlay;

import java.util.*;
import java.util.function.*;

/** Ordered metadata/provider registration and shared categorical caches per consumer context. */
public final class OverlayRegistry<C> {
  private final String id;
  private final Map<String, OverlayMetric<C>> metrics = new LinkedHashMap<>();
  private final Map<C, Map<String, BlockOverlayCache>> caches = new HashMap<>();

  public OverlayRegistry(String id) {
    validateId(id);
    this.id = id;
  }

  public String id() {
    return id;
  }

  public static void validateId(String id) {
    if (id == null || !id.matches("[a-z0-9_.:/-]{1,128}") || id.equals("off"))
      throw new IllegalArgumentException("Invalid overlay ID");
  }

  public <T extends OverlayMetric<C>> T register(T metric) {
    validateId(metric.id());
    if (metrics.putIfAbsent(metric.id(), metric) != null)
      throw new IllegalArgumentException("Duplicate metric");
    return metric;
  }

  public OverlayMetric<C> metric(String id) {
    return metrics.get(id);
  }

  public List<OverlayMetric<C>> metrics() {
    return List.copyOf(metrics.values());
  }

  public boolean accepts(String metric, String filter) {
    var m = metrics.get(metric);
    return metric.equals("off")
        ? filter.isEmpty()
        : m instanceof ScalarMetric<?> || m instanceof VectorMetric<?>
            ? filter.isEmpty()
            : m instanceof CategoricalMetric<?> c && c.category(filter) != null;
  }

  public BlockOverlayCache blockCache(
      C context, CategoricalMetric<C> metric, BlockBox box, IntPredicate contains) {
    return caches
        .computeIfAbsent(context, c -> new HashMap<>())
        .computeIfAbsent(
            metric.id(),
            id ->
                new BlockOverlayCache(
                    box,
                    contains,
                    i -> metric.provider().sample(context, box.x(i), box.y(i), box.z(i)),
                    metric.allowedMask()));
  }

  public void invalidate(C context, int x, int y, int z) {
    var map = caches.get(context);
    if (map != null) map.values().forEach(c -> c.invalidate(x, y, z));
  }

  public void invalidateColumns(C context, int minX, int minZ, int maxX, int maxZ) {
    var map = caches.get(context);
    if (map != null) map.values().forEach(c -> c.invalidateColumnRange(minX, minZ, maxX, maxZ));
  }

  public void invalidateAll() {
    caches.values().forEach(m -> m.values().forEach(BlockOverlayCache::invalidateAll));
  }

  public void removeContext(C context) {
    caches.remove(context);
  }

  public void removeContexts(Predicate<C> predicate) {
    caches.keySet().removeIf(predicate);
  }

  public void clearCaches() {
    caches.clear();
  }

  public Set<C> cachedContexts() {
    return Set.copyOf(caches.keySet());
  }
}
