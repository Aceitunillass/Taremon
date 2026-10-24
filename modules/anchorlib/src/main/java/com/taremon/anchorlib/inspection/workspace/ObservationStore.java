package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import net.minecraft.nbt.*;

/** Observer-only state. No ecological quantities or timers are mutated by observation. */
public final class ObservationStore {
  public final SubjectRegistry subjects = new SubjectRegistry();
  public final EventAggregator anchorHistory = new EventAggregator();
  public final TrendStore trends = new TrendStore();
  private final Map<String, Long> totals = new LinkedHashMap<>();

  public long total(String event) {
    return totals.getOrDefault(event, 0L);
  }

  private final Map<UUID, HistoryLog> histories = new LinkedHashMap<>();
  private final Map<UUID, Map<String, String>> states = new LinkedHashMap<>();

  public HistoryLog history(UUID id) {
    var result = histories.computeIfAbsent(id, k -> new HistoryLog(128));
    while (histories.size() > 2048) {
      UUID old = histories.keySet().iterator().next();
      histories.remove(old);
      states.remove(old);
    }
    return result;
  }

  public String previous(UUID id, String key, String next) {
    history(id);
    return states.computeIfAbsent(id, k -> new LinkedHashMap<>()).put(key, next);
  }

  public void event(HistoryLog.Event e, boolean aggregate) {
    if (e.type().equals("BORN") || e.type().equals("DIED")) totals.merge(e.type(), 1L, Long::sum);
    history(e.subject()).add(e);
    if (aggregate) anchorHistory.add(e);
    while (histories.size() > 2048) {
      UUID id = histories.keySet().iterator().next();
      histories.remove(id);
      states.remove(id);
    }
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var counts = new CompoundTag();
    totals.forEach(counts::putLong);
    t.put("EventTotals", counts);
    t.put("Subjects", subjects.save());
    t.put("AnchorHistory", anchorHistory.save());
    t.put("Trends", trends.save());
    var rows = new ListTag();
    for (var e : histories.entrySet()) {
      var row = e.getValue().save();
      row.putUUID("Id", e.getKey());
      var st = new CompoundTag();
      states.getOrDefault(e.getKey(), Map.of()).forEach(st::putString);
      row.put("State", st);
      rows.add(row);
    }
    t.put("Individuals", rows);
    return t;
  }

  public void load(CompoundTag t) {
    totals.clear();
    var counts = t.getCompound("EventTotals");
    counts.getAllKeys().forEach(k -> totals.put(k, Math.max(0, counts.getLong(k))));
    subjects.load(t.getCompound("Subjects"));
    anchorHistory.load(t.getCompound("AnchorHistory"));
    trends.load(t.getCompound("Trends"));
    histories.clear();
    states.clear();
    for (var raw : t.getList("Individuals", 10)) {
      var row = (CompoundTag) raw;
      if (!row.hasUUID("Id") || histories.size() >= 2048) continue;
      UUID id = row.getUUID("Id");
      history(id).load(row);
      var st = row.getCompound("State");
      var map = new LinkedHashMap<String, String>();
      st.getAllKeys().forEach(k -> map.put(k, st.getString(k)));
      states.put(id, map);
    }
  }
}
