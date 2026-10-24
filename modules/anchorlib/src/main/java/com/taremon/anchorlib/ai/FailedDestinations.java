package com.taremon.anchorlib.ai;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Bounded local route memory, addressed by position rather than species or entity class. */
public final class FailedDestinations {
  private final LinkedHashMap<Long, Long> expiry = new LinkedHashMap<>();

  public void fail(long key, long now, long duration) {
    expiry.remove(key);
    expiry.put(key, now + Math.max(1, duration));
    while (expiry.size() > 16) expiry.remove(expiry.keySet().iterator().next());
  }

  public boolean blocked(long key, long now) {
    expiry.entrySet().removeIf(e -> e.getValue() <= now);
    return expiry.containsKey(key);
  }

  public void success(long key) {
    expiry.remove(key);
  }

  public int size() {
    return expiry.size();
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var list = new ListTag();
    expiry.forEach(
        (key, until) -> {
          var row = new CompoundTag();
          row.putLong("Key", key);
          row.putLong("Until", until);
          list.add(row);
        });
    t.put("Failed", list);
    t.putInt("Version", 1);
    return t;
  }

  public void load(CompoundTag t) {
    expiry.clear();
    var list = t.getList("Failed", 10);
    for (int i = 0; i < Math.min(16, list.size()); i++) {
      var row = list.getCompound(i);
      expiry.put(row.getLong("Key"), row.getLong("Until"));
    }
  }
}
