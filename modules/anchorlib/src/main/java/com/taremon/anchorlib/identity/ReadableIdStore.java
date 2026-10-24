package com.taremon.anchorlib.identity;

import java.util.*;

/** Persistent per-domain numbers, with a UUID directory for unloaded references. Numbers never reused. */
public final class ReadableIdStore {
  public record Entry(UUID uuid, String domain, String label, long number) {
    public String readable() {
      return label + " #" + number;
    }
  }

  private final Map<UUID, Entry> entries = new LinkedHashMap<>();
  private final Map<String, Long> next = new HashMap<>();
  private final Map<String, Map<Long, UUID>> claims = new HashMap<>();

  public Entry assign(UUID uuid, String domain, String label, long requested) {
    Entry old = entries.get(uuid);
    if (old != null) return old;
    Map<Long, UUID> used = claims.computeIfAbsent(domain, k -> new HashMap<>());
    long number =
        requested > 0 && !used.containsKey(requested) ? requested : next.getOrDefault(domain, 1L);
    while (used.containsKey(number)) number = Math.incrementExact(number);
    if (number == Long.MAX_VALUE) throw new IllegalStateException("Readable ID domain exhausted");
    next.put(domain, Math.max(next.getOrDefault(domain, 1L), number + 1));
    used.put(number, uuid);
    Entry e = new Entry(uuid, domain, label, number);
    entries.put(uuid, e);
    return e;
  }

  public Entry get(UUID uuid) {
    return entries.get(uuid);
  }

  public Collection<Entry> entries() {
    return Collections.unmodifiableCollection(entries.values());
  }

  public Map<String, Long> counters() {
    return Collections.unmodifiableMap(next);
  }

  public void restoreCounter(String domain, long value) {
    if (value > 0) next.merge(domain, value, Math::max);
  }
}
