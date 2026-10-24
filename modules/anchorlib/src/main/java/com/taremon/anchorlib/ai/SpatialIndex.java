package com.taremon.anchorlib.ai;

import java.util.*;
import java.util.function.Predicate;

/** Generic 3-D loaded-object buckets, exact radius filter after local bucket lookup. */
public final class SpatialIndex<T> {
  public record Point<T>(UUID id, double x, double y, double z, T value) {}

  private record Bucket(int x, int y, int z) {}

  private final double size;
  private final Map<UUID, Point<T>> points = new HashMap<>();
  private final Map<Bucket, LinkedHashSet<UUID>> buckets = new HashMap<>();

  public SpatialIndex(double size) {
    if (!(size > 0) || !Double.isFinite(size)) throw new IllegalArgumentException();
    this.size = size;
  }

  private Bucket bucket(double x, double y, double z) {
    return new Bucket(
        (int) Math.floor(x / size), (int) Math.floor(y / size), (int) Math.floor(z / size));
  }

  public void update(UUID id, double x, double y, double z, T value) {
    if (!Double.isFinite(x + y + z)) {
      remove(id);
      return;
    }
    var next = new Point<T>(id, x, y, z, value);
    var old = points.put(id, next);
    var at = bucket(x, y, z);
    if (old != null) {
      var prior = bucket(old.x(), old.y(), old.z());
      if (prior.equals(at)) return;
      removeBucket(prior, id);
    }
    buckets.computeIfAbsent(at, k -> new LinkedHashSet<>()).add(id);
  }

  private void removeBucket(Bucket b, UUID id) {
    var ids = buckets.get(b);
    if (ids != null) {
      ids.remove(id);
      if (ids.isEmpty()) buckets.remove(b);
    }
  }

  public void remove(UUID id) {
    var p = points.remove(id);
    if (p != null) removeBucket(bucket(p.x(), p.y(), p.z()), id);
  }

  public List<T> query(
      double x, double y, double z, double radius, int maximum, Predicate<T> predicate) {
    if (maximum <= 0
        || !Double.isFinite(x)
        || !Double.isFinite(y)
        || !Double.isFinite(z)
        || !Double.isFinite(radius)
        || radius < 0
        || radius > 128) return List.of();
    var low = bucket(x - radius, y - radius, z - radius);
    var high = bucket(x + radius, y + radius, z + radius);
    Comparator<Point<T>> order =
        Comparator.comparingDouble(
                (Point<T> p) ->
                    (p.x() - x) * (p.x() - x)
                        + (p.y() - y) * (p.y() - y)
                        + (p.z() - z) * (p.z() - z))
            .thenComparing(
                Point::id,
                (a, b) -> {
                  int uuidOrder =
                      Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
                  return uuidOrder != 0
                      ? uuidOrder
                      : Long.compareUnsigned(
                          a.getLeastSignificantBits(), b.getLeastSignificantBits());
                });
    var nearest = new PriorityQueue<Point<T>>(Math.min(maximum, 64), order.reversed());
    for (long X = low.x(); X <= high.x(); X++)
      for (long Y = low.y(); Y <= high.y(); Y++)
        for (long Z = low.z(); Z <= high.z(); Z++) {
          var ids = buckets.get(new Bucket((int) X, (int) Y, (int) Z));
          if (ids == null) continue;
          for (var id : ids) {
            var p = points.get(id);
            double d =
                (p.x() - x) * (p.x() - x) + (p.y() - y) * (p.y() - y) + (p.z() - z) * (p.z() - z);
            if (d <= radius * radius && predicate.test(p.value())) {
              if (nearest.size() < maximum) nearest.add(p);
              else if (order.compare(p, nearest.peek()) < 0) {
                nearest.poll();
                nearest.add(p);
              }
            }
          }
        }
    var found = new ArrayList<>(nearest);
    found.sort(order);
    return found.stream().map(Point::value).toList();
  }

  public int size() {
    return points.size();
  }

  public void clear() {
    points.clear();
    buckets.clear();
  }
}
