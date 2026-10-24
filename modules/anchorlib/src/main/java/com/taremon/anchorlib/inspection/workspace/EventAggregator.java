package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import net.minecraft.nbt.*;

/** Same event family, <=600 simulated ticks, same/immediately adjacent cell. */
public final class EventAggregator {
  public static final long WINDOW = 600;

  public static final class Group {
    public final HistoryLog.Event event;
    public final Set<UUID> subjects = new LinkedHashSet<>();
    public final Map<String, Integer> details = new LinkedHashMap<>();

    Group(HistoryLog.Event e) {
      event = e;
    }

    public int count() {
      return subjects.size();
    }
  }

  private final ArrayList<Group> groups = new ArrayList<>();

  public void add(HistoryLog.Event e) {
    var g =
        groups.stream()
            .filter(
                v ->
                    v.event.type().equals(e.type())
                        && e.tick() - v.event.tick() >= 0
                        && e.tick() - v.event.tick() <= WINDOW
                        && Math.abs(e.x() - v.event.x())
                                + Math.abs(e.y() - v.event.y())
                                + Math.abs(e.z() - v.event.z())
                            <= 1)
            .reduce((a, b) -> b)
            .orElse(null);
    if (g == null) {
      g = new Group(e);
      groups.add(g);
    }
    if (g.subjects.add(e.subject())) g.details.merge(e.detail(), 1, Integer::sum);
    while (groups.size() > 256) groups.remove(0);
  }

  public List<Group> newest() {
    var a = new ArrayList<>(groups);
    Collections.reverse(a);
    return a;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var a = new ListTag();
    for (var g : groups) {
      var h = new HistoryLog(1);
      h.add(g.event);
      var v = h.save();
      var ids = new ListTag();
      g.subjects.forEach(id -> ids.add(StringTag.valueOf(id.toString())));
      v.put("Subjects", ids);
      var ds = new CompoundTag();
      g.details.forEach(ds::putInt);
      v.put("Details", ds);
      a.add(v);
    }
    t.put("Groups", a);
    return t;
  }

  public void load(CompoundTag t) {
    groups.clear();
    for (var raw : t.getList("Groups", 10)) {
      var v = (CompoundTag) raw;
      var h = new HistoryLog(1);
      h.load(v);
      if (h.newest().isEmpty()) continue;
      var g = new Group(h.newest().getFirst());
      for (var id : v.getList("Subjects", 8))
        try {
          g.subjects.add(UUID.fromString(id.getAsString()));
        } catch (IllegalArgumentException ignored) {
        }
      var ds = v.getCompound("Details");
      ds.getAllKeys().forEach(k -> g.details.put(k, ds.getInt(k)));
      groups.add(g);
    }
    while (groups.size() > 256) groups.remove(0);
  }
}
