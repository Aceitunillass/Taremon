package com.taremon.anchorlib.ai;

import java.util.*;
import net.minecraft.nbt.*;

/** Bounded escalating cooldown per target; success clears failure history. */
public final class FailedTargetMemory {
  public record Failure(int count, long last, long until, String reason) {}

  private final LinkedHashMap<TargetKey, Failure> entries = new LinkedHashMap<>();

  public void fail(TargetKey key, long now, String reason) {
    if (key instanceof TargetKey.NoTarget) return;
    var old = entries.remove(key);
    int n =
        old != null && now >= old.last() && now - old.last() <= 2400
            ? Math.min(Integer.MAX_VALUE - 1, old.count()) + 1
            : 1;
    long delay = n == 1 ? 400 : n == 2 ? 800 : 1600;
    entries.put(key, new Failure(n, now, now + Math.min(2400, delay), reason));
    while (entries.size() > 32) entries.remove(entries.keySet().iterator().next());
  }

  public boolean blocked(TargetKey key, long now) {
    var f = entries.get(key);
    return f != null && now >= f.last() && now < f.until();
  }

  public void success(TargetKey key) {
    entries.remove(key);
  }

  public Map<TargetKey, Failure> entries() {
    return Map.copyOf(entries);
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putInt("Version", 1);
    var list = new ListTag();
    entries.forEach(
        (k, v) -> {
          var row = new CompoundTag();
          row.putString("Key", k.encoded());
          row.putInt("Count", v.count());
          row.putLong("Last", v.last());
          row.putLong("Until", v.until());
          row.putString("Reason", v.reason());
          list.add(row);
        });
    t.put("Entries", list);
    return t;
  }

  public void load(CompoundTag t) {
    entries.clear();
    var l = t.getList("Entries", 10);
    for (int i = 0; i < Math.min(32, l.size()); i++) {
      var r = l.getCompound(i);
      entries.put(
          TargetKey.parse(r.getString("Key")),
          new Failure(
              Math.max(1, r.getInt("Count")),
              Math.max(0, r.getLong("Last")),
              Math.max(0, r.getLong("Until")),
              r.getString("Reason")));
    }
  }
}
