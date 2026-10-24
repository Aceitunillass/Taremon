package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

import java.util.*;
import java.util.function.Predicate;
import com.taremon.anchorlib.environment.CellKey3D;

/** Derived loaded-owner index; bounded claims and identity-preserving local cell buckets. */
public final class TerritoryIndex {
  public static final int OWNER_BUDGET = 128;
  private final Map<UUID, TerritoryDescriptor> owners = new LinkedHashMap<>();
  private final Map<Long, Set<UUID>> cells = new HashMap<>();
  private final Map<UUID, Set<Long>> covered = new HashMap<>();
  private final Map<UUID, Long> centers = new HashMap<>();

  public void update(TerritoryDescriptor d, double ox, double oy, double oz) {
    var old = owners.get(d.owner);
    if (old == null && owners.size() >= OWNER_BUDGET) return;
    long center =
        CellKey3D.pack(
            (int) Math.floor((d.x - ox) / 3),
            (int) Math.floor((d.y - oy) / 3),
            (int) Math.floor((d.z - oz) / 3));
    boolean moved =
        old == null || !Objects.equals(centers.get(d.owner), center) || old.radius != d.radius;
    owners.put(d.owner, d.copy());
    if (!moved) return;
    unindex(d.owner);
    var keys = new HashSet<Long>();
    int cx = (int) Math.floor((d.x - ox) / 3),
        cy = (int) Math.floor((d.y - oy) / 3),
        cz = (int) Math.floor((d.z - oz) / 3),
        r = Math.min(5, (int) Math.ceil(d.radius / 3) + 1);
    for (int x = -r; x <= r; x++)
      for (int y = -r; y <= r; y++)
        for (int z = -r; z <= r; z++) {
          long key = CellKey3D.pack(cx + x, cy + y, cz + z);
          keys.add(key);
          cells.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(d.owner);
        }
    covered.put(d.owner, keys);
    centers.put(d.owner, center);
  }

  private void unindex(UUID id) {
    var keys = covered.remove(id);
    if (keys != null)
      for (long key : keys) {
        var bucket = cells.get(key);
        bucket.remove(id);
        if (bucket.isEmpty()) cells.remove(key);
      }
  }

  public void remove(UUID id) {
    unindex(id);
    owners.remove(id);
    centers.remove(id);
  }

  public void prune(Predicate<UUID> active) {
    for (var id : List.copyOf(owners.keySet())) if (!active.test(id)) remove(id);
  }

  public List<TerritoryDescriptor> overlaps(long cell, double x, double y, double z, UUID self) {
    var out = new ArrayList<TerritoryDescriptor>();
    for (var id : cells.getOrDefault(cell, Set.of()))
      if (!id.equals(self)) {
        var d = owners.get(id);
        if (d != null && d.pressure(x, y, z) > 0) out.add(d.copy());
      }
    return List.copyOf(out);
  }

  public double pressure(long cell, double x, double y, double z, UUID self) {
    double max = 0;
    for (var id : cells.getOrDefault(cell, Set.of()))
      if (!id.equals(self)) {
        var d = owners.get(id);
        if (d != null) max = Math.max(max, d.pressure(x, y, z));
      }
    return max;
  }

  public int size() {
    return owners.size();
  }
}
