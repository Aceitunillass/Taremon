package com.taremon.anchorlib.psychology;

import java.util.*;
import com.taremon.anchorlib.ai.TargetKey;
import net.minecraft.nbt.*;

/** Optional acquired locations. A consumer must revalidate the physical opportunity. */
public final class PlaceAffinities {
  public enum Type {
    RESOURCE,
    SAFE_PERCH,
    NEST_SITE,
    SHELL_RESOURCE,
    SHELTER
  }

  public record Place(
      Type type,
      TargetKey target,
      double strength,
      long lastSuccess,
      long lastFailure,
      long decayedAt) {}

  private final LinkedHashMap<String, Place> entries = new LinkedHashMap<>();

  public void update(Type type, TargetKey target, boolean success, long now) {
    decay(now);
    String k = type + "/" + target.encoded();
    var old = entries.remove(k);
    double value =
        Math.max(0, Math.min(1, (old == null ? 0 : old.strength()) + (success ? .20 : -.25)));
    entries.put(
        k,
        new Place(
            type,
            target,
            value,
            success ? now : old == null ? 0 : old.lastSuccess(),
            success ? old == null ? 0 : old.lastFailure() : now,
            now));
    while (entries.size() > 8) {
      var weak =
          entries.entrySet().stream()
              .min(Comparator.comparingDouble(e -> e.getValue().strength()))
              .orElseThrow();
      entries.remove(weak.getKey());
    }
  }

  public void hear(Place source, double confidence) {
    String k = source.type() + "/" + source.target().encoded();
    double strength = source.strength() * confidence;
    var old = entries.get(k);
    if (strength < .001 || old != null && old.strength() >= strength) return;
    entries.put(
        k,
        new Place(
            source.type(),
            source.target(),
            strength,
            source.lastSuccess(),
            source.lastFailure(),
            source.decayedAt()));
    while (entries.size() > 8) entries.remove(entries.keySet().iterator().next());
  }

  public List<Place> inspectionEntries(long now) {
    return entries.values().stream()
        .map(
            p -> {
              long n = Math.max(0, now - p.decayedAt()) / 2400;
              return n == 0
                  ? p
                  : new Place(
                      p.type(),
                      p.target(),
                      p.strength() * Math.pow(.95, n),
                      p.lastSuccess(),
                      p.lastFailure(),
                      p.decayedAt() + n * 2400);
            })
        .toList();
  }

  public List<Place> entries(long now) {
    decay(now);
    return List.copyOf(entries.values());
  }

  private void decay(long now) {
    entries.replaceAll(
        (key, p) -> {
          long n = Math.max(0, now - p.decayedAt()) / 2400;
          return n == 0
              ? p
              : new Place(
                  p.type(),
                  p.target(),
                  p.strength() * Math.pow(.95, n),
                  p.lastSuccess(),
                  p.lastFailure(),
                  p.decayedAt() + n * 2400);
        });
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    var list = new ListTag();
    for (var p : entries.values()) {
      var r = new CompoundTag();
      r.putString("Type", p.type().name());
      r.putString("Target", p.target().encoded());
      r.putDouble("Strength", p.strength());
      r.putLong("Success", p.lastSuccess());
      r.putLong("Failure", p.lastFailure());
      r.putLong("Decay", p.decayedAt());
      list.add(r);
    }
    t.put("Places", list);
    return t;
  }

  public void load(CompoundTag t) {
    entries.clear();
    var l = t.getList("Places", 10);
    for (int i = 0; i < Math.min(8, l.size()); i++) {
      var r = l.getCompound(i);
      try {
        var type = Type.valueOf(r.getString("Type"));
        var key = TargetKey.parse(r.getString("Target"));
        entries.put(
            type + "/" + key.encoded(),
            new Place(
                type,
                key,
                com.taremon.anchorlib.ai.UtilityEngine.unit(r.getDouble("Strength")),
                r.getLong("Success"),
                r.getLong("Failure"),
                r.getLong("Decay")));
      } catch (IllegalArgumentException ignored) {
      }
    }
  }
}
