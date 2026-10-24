package com.taremon.anchorlib.inspection.workspace;

import java.util.*;
import net.minecraft.nbt.*;

/** Anchor-local stable names, including tombstones. No world queries. */
public final class SubjectRegistry {
  private final Set<UUID> departed = new HashSet<>();
  private final LinkedHashMap<UUID, InspectableSubject> subjects = new LinkedHashMap<>();
  private final Map<String, Long> counters = new LinkedHashMap<>();
  // The registry can legitimately exceed the history limit: living subjects are never evicted.
  // Index only evictable entries, by original registration order (not death/update order).
  private final Map<UUID, Long> insertionOrder = new HashMap<>();
  private final NavigableMap<Long, UUID> tombstones = new TreeMap<>();
  private long nextOrder;

  private void index(UUID id, boolean alive) {
    long order = insertionOrder.computeIfAbsent(id, k -> nextOrder++);
    if (alive) tombstones.remove(order);
    else tombstones.put(order, id);
  }

  public InspectableSubject update(
      UUID id,
      String type,
      InspectableSubject.Kind kind,
      boolean alive,
      boolean loaded,
      double x,
      double y,
      double z,
      long rev) {
    var old = subjects.get(id);
    boolean repair =
        old != null
            && !generic(type)
            && (generic(old.type())
                || old.displayId().startsWith("Subject ")
                || old.displayId().startsWith("Sujeto "));
    String label =
        old == null || repair ? type + " " + counters.merge(type, 1L, Long::sum) : old.displayId();
    var value = new InspectableSubject(id, label, type, kind, alive, loaded, x, y, z, rev);
    subjects.put(id, value);
    index(id, alive);
    departed.remove(id);
    trim();
    return value;
  }

  private static boolean generic(String s) {
    return s == null
        || s.isBlank()
        || s.equalsIgnoreCase("Subject")
        || s.equalsIgnoreCase("Related subject");
  }

  private void trim() {
    while (subjects.size() > 4096 && !tombstones.isEmpty()) {
      var entry = tombstones.pollFirstEntry();
      UUID id = entry.getValue();
      subjects.remove(id);
      insertionOrder.remove(id);
      departed.remove(id);
    }
  }

  public InspectableSubject get(UUID id) {
    return subjects.get(id);
  }

  public String label(UUID id) {
    var s = get(id);
    return s == null ? "Related subject" : s.displayId();
  }

  public void departed(UUID id, boolean outside) {
    if (outside) departed.add(id);
    else departed.remove(id);
  }

  public List<InspectableSubject> allLiving() {
    return subjects.values().stream()
        .filter(InspectableSubject::alive)
        .filter(
            s ->
                s.kind() == InspectableSubject.Kind.ENTITY
                    || s.kind() == InspectableSubject.Kind.COLONY
                    || s.kind() == InspectableSubject.Kind.BIOMASS_ORGANISM)
        .toList();
  }

  public List<InspectableSubject> living() {
    return allLiving().stream().filter(s -> !departed.contains(s.id())).toList();
  }

  public List<InspectableSubject> search(String group, String query) {
    String q = query.toLowerCase(Locale.ROOT);
    return living().stream()
        .filter(
            s ->
                group.equals("All")
                    || group.equals("Animals") && s.kind() == InspectableSubject.Kind.ENTITY
                    || group.equals("Colonies")
                        && (s.kind() == InspectableSubject.Kind.COLONY
                            || s.kind() == InspectableSubject.Kind.BIOMASS_ORGANISM)
                    || s.type().equals(group))
        .filter(s -> s.displayId().toLowerCase(Locale.ROOT).contains(q))
        .toList();
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var cs = new CompoundTag();
    counters.forEach(cs::putLong);
    t.put("Counters", cs);
    var list = new ListTag();
    for (var s : subjects.values()) {
      var row = new CompoundTag();
      row.putUUID("Id", s.id());
      row.putString("Label", s.displayId());
      row.putString("Type", s.type());
      row.putString("Kind", s.kind().name());
      row.putBoolean("Alive", s.alive());
      row.putBoolean("Departed", departed.contains(s.id()));
      row.putDouble("X", s.x());
      row.putDouble("Y", s.y());
      row.putDouble("Z", s.z());
      list.add(row);
    }
    t.put("Subjects", list);
    return t;
  }

  public void load(CompoundTag t) {
    subjects.clear();
    counters.clear();
    departed.clear();
    insertionOrder.clear();
    tombstones.clear();
    nextOrder = 0;
    var c = t.getCompound("Counters");
    c.getAllKeys().forEach(k -> counters.put(k, Math.max(0, c.getLong(k))));
    for (var raw : t.getList("Subjects", 10)) {
      var s = (CompoundTag) raw;
      if (s.getBoolean("Departed") && s.hasUUID("Id")) departed.add(s.getUUID("Id"));
      try {
        var value =
            new InspectableSubject(
                s.getUUID("Id"),
                s.getString("Label"),
                s.getString("Type"),
                InspectableSubject.Kind.valueOf(s.getString("Kind")),
                s.getBoolean("Alive"),
                false,
                s.getDouble("X"),
                s.getDouble("Y"),
                s.getDouble("Z"),
                0);
        subjects.put(value.id(), value);
        index(value.id(), value.alive());
      } catch (IllegalArgumentException ignored) {
      }
    }
    trim();
  }
}
