package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import net.minecraft.nbt.*;

/** Significant events only. Milestones preferentially survive bounded eviction. */
public final class HistoryLog {
  public record Event(
      long tick,
      String type,
      UUID subject,
      String label,
      String detail,
      int severity,
      boolean milestone,
      int x,
      int y,
      int z) {}

  private final int capacity;
  private final ArrayList<Event> events = new ArrayList<>();

  public HistoryLog(int capacity) {
    this.capacity = capacity;
  }

  public void add(Event e) {
    events.add(e);
    while (events.size() > capacity) {
      int at = 0;
      for (int i = 0; i < events.size(); i++)
        if (!events.get(i).milestone()) {
          at = i;
          break;
        }
      events.remove(at);
    }
  }

  public List<Event> newest() {
    var copy = new ArrayList<>(events);
    Collections.reverse(copy);
    return copy;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var a = new ListTag();
    for (var e : events) {
      var v = new CompoundTag();
      v.putLong("Tick", e.tick());
      v.putString("Type", e.type());
      v.putUUID("Subject", e.subject());
      v.putString("Label", e.label());
      v.putString("Detail", e.detail());
      v.putInt("Severity", e.severity());
      v.putBoolean("Milestone", e.milestone());
      v.putInt("X", e.x());
      v.putInt("Y", e.y());
      v.putInt("Z", e.z());
      a.add(v);
    }
    t.put("Events", a);
    return t;
  }

  public void load(CompoundTag t) {
    events.clear();
    for (var raw : t.getList("Events", 10)) {
      var v = (CompoundTag) raw;
      if (v.hasUUID("Subject"))
        add(
            new Event(
                v.getLong("Tick"),
                v.getString("Type"),
                v.getUUID("Subject"),
                v.getString("Label"),
                v.getString("Detail"),
                v.getInt("Severity"),
                v.getBoolean("Milestone"),
                v.getInt("X"),
                v.getInt("Y"),
                v.getInt("Z")));
    }
  }
}
