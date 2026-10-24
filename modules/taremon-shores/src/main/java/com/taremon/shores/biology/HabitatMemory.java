package com.taremon.shores.biology;

import java.util.*;
import net.minecraft.nbt.*;

/** Bounded observations captured in the occupied cell; remote cache updates are never read. */
public final class HabitatMemory {
  public record Observation(
      double score, double food, long when, net.minecraft.world.phys.Vec3 position) {
    public Observation(double score, double food, long when) {
      this(score, food, when, null);
    }
  }

  private final LinkedHashMap<Long, Observation> cells = new LinkedHashMap<>();

  public void observe(long cell, double score, double food, long now) {
    observe(cell, score, food, now, null);
  }

  public void observe(
      long cell, double score, double food, long now, net.minecraft.world.phys.Vec3 position) {
    if (!Double.isFinite(score)
        || score < 0
        || !Double.isFinite(food)
        || position != null
            && (!Double.isFinite(position.x)
                || !Double.isFinite(position.y)
                || !Double.isFinite(position.z))) return;
    cells.remove(cell);
    cells.put(
        cell, new Observation(Math.max(0, Math.min(1, score)), Math.max(0, food), now, position));
    while (cells.size() > 64) cells.remove(cells.keySet().iterator().next());
  }

  public Observation recall(long cell, long now) {
    var v = cells.get(cell);
    return v != null && now >= v.when && now - v.when <= 2400 ? v : null;
  }

  /** Only positions the organism actually occupied; never remote environmental values. */
  public java.util.List<Observation> better(double current, long now) {
    return cells.values().stream()
        .filter(
            v ->
                v.position != null
                    && now >= v.when
                    && now - v.when <= 2400
                    && HabitatSeeking.better(current, v.score))
        .sorted(java.util.Comparator.comparingDouble(Observation::score).reversed())
        .limit(3)
        .toList();
  }

  public void save(CompoundTag root) {
    var list = new ListTag();
    cells.forEach(
        (key, v) -> {
          var t = new CompoundTag();
          t.putLong("Cell", key);
          t.putDouble("Score", v.score);
          t.putDouble("Food", v.food);
          t.putLong("When", v.when);
          if (v.position != null) {
            t.putDouble("X", v.position.x);
            t.putDouble("Y", v.position.y);
            t.putDouble("Z", v.position.z);
          }
          list.add(t);
        });
    root.put("HabitatMemory", list);
  }

  public void load(CompoundTag root) {
    cells.clear();
    var list = root.getList("HabitatMemory", 10);
    for (int i = Math.max(0, list.size() - 64); i < list.size(); i++) {
      var t = list.getCompound(i);
      observe(
          t.getLong("Cell"),
          t.getDouble("Score"),
          t.getDouble("Food"),
          t.getLong("When"),
          t.contains("X")
              ? new net.minecraft.world.phys.Vec3(
                  t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"))
              : null);
    }
  }
}
