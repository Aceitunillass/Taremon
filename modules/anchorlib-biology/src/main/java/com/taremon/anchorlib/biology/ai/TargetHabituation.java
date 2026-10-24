package com.taremon.anchorlib.biology.ai;

import java.util.*;
import net.minecraft.nbt.*;

/** Bounded stimulus-specific memory for harmless completed investigations, not threats or food.
 * Responsiveness recovers after separation in time. No new target can be inferred from memory. */
public final class TargetHabituation {
  private final LinkedHashMap<UUID, Long> contacts = new LinkedHashMap<>();

  public void contact(UUID id, long now) {
    if (id == null) return;
    contacts.remove(id);
    contacts.put(id, now);
    while (contacts.size() > 32) contacts.remove(contacts.keySet().iterator().next());
  }

  public double novelty(UUID id, long now) {
    Long seen = contacts.get(id);
    if (seen == null || now < seen) return 1;
    return .1 + .9 * Math.min(1, (now - seen) / 1200.0);
  }

  public CompoundTag save() {
    var out = new CompoundTag();
    var list = new ListTag();
    contacts.forEach(
        (id, when) -> {
          var t = new CompoundTag();
          t.putUUID("Id", id);
          t.putLong("When", when);
          list.add(t);
        });
    out.put("Contacts", list);
    return out;
  }

  public void load(CompoundTag t) {
    contacts.clear();
    var list = t.getList("Contacts", Tag.TAG_COMPOUND);
    for (int i = Math.max(0, list.size() - 32); i < list.size(); i++) {
      var row = list.getCompound(i);
      if (row.hasUUID("Id")) contact(row.getUUID("Id"), Math.max(0, row.getLong("When")));
    }
  }

  public int size() {
    return contacts.size();
  }
}
