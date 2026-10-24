package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import net.minecraft.nbt.*;
import com.taremon.anchorlib.time.SimulationCalendar;

/** Bounded multi-resolution samples in simulation time, shared by all registered metrics. */
public final class TrendStore {
  public record Sample(long tick, Map<String, Double> values) {
    public Sample {
      values = Map.copyOf(values);
    }
  }

  private final List<ArrayDeque<Sample>> levels =
      List.of(new ArrayDeque<>(), new ArrayDeque<>(), new ArrayDeque<>());
  public static final long[] INTERVAL = {100, 1000, 6000}, DAYS = {1, 7, 30};

  public boolean needsSample(long tick) {
    var q = levels.getFirst();
    return q.isEmpty() || tick / INTERVAL[0] > q.getLast().tick() / INTERVAL[0];
  }

  public void sample(long tick, Map<String, Double> values) {
    var clean = new LinkedHashMap<String, Double>();
    values.forEach(
        (k, v) -> {
          if (clean.size() < 32 && k != null && v != null && Double.isFinite(v)) clean.put(k, v);
        });
    for (int i = 0; i < 3; i++) {
      var q = levels.get(i);
      if (q.isEmpty() || tick / INTERVAL[i] > q.getLast().tick() / INTERVAL[i])
        q.addLast(new Sample(tick, clean));
      while (!q.isEmpty()
          && (tick - q.getFirst().tick() > DAYS[i] * SimulationCalendar.TICKS_PER_DAY
              || q.size() > 361)) q.removeFirst();
    }
  }

  public List<Sample> window(long now, long duration, int max) {
    if (max < 2) throw new IllegalArgumentException("At least two trend points");
    var merged = new TreeMap<Long, Sample>();
    for (int i = 2; i >= 0; i--)
      for (var p : levels.get(i))
        if (duration == 0 || p.tick() >= now - duration) merged.put(p.tick(), p);
    var rows = new ArrayList<>(merged.values());
    if (rows.size() <= max) return rows;
    var out = new ArrayList<Sample>();
    for (int i = 0; i < max; i++)
      out.add(rows.get((int) ((long) i * (rows.size() - 1) / (max - 1))));
    return out;
  }

  public int size() {
    return levels.stream().mapToInt(Collection::size).sum();
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    for (int i = 0; i < 3; i++) {
      var a = new ListTag();
      for (var s : levels.get(i)) {
        var row = new CompoundTag();
        row.putLong("Tick", s.tick());
        var vs = new CompoundTag();
        s.values().forEach(vs::putDouble);
        row.put("Values", vs);
        a.add(row);
      }
      t.put("Level" + i, a);
    }
    return t;
  }

  public void load(CompoundTag t) {
    for (int i = 0; i < 3; i++) {
      var q = levels.get(i);
      q.clear();
      for (var raw : t.getList("Level" + i, 10)) {
        var v = (CompoundTag) raw;
        var vs = v.getCompound("Values");
        var map = new LinkedHashMap<String, Double>();
        vs.getAllKeys().stream()
            .limit(32)
            .forEach(
                k -> {
                  double n = vs.getDouble(k);
                  if (Double.isFinite(n)) map.put(k, n);
                });
        if (q.size() < 361) q.addLast(new Sample(v.getLong("Tick"), map));
      }
    }
  }

  public static List<Double> normalize(List<Double> values) {
    double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0),
        max = values.stream().mapToDouble(Double::doubleValue).max().orElse(0);
    double range = max - min;
    // Finite endpoints can still overflow their difference (e.g. -MAX_VALUE..MAX_VALUE).
    // Keep the original arithmetic for ordinary metrics, preserving its rounding exactly.
    boolean overflow = Double.isFinite(min) && Double.isFinite(max) && Double.isInfinite(range);
    return values.stream()
        .map(v -> max == min ? .5
            : overflow ? (v / 2 - min / 2) / (max / 2 - min / 2) : (v - min) / range)
        .toList();
  }
}
