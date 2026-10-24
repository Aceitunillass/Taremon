package com.taremon.anchorlib.inspection.protocol;

import java.util.*;

/** UI-independent bounded cache and request coalescing. No client classloading on server. */
public final class InspectorSectionCache {
  private record Key(UUID target, String section, int page) {}

  private final LinkedHashMap<Key, InspectorProtocol.Document> pages = new LinkedHashMap<>();
  private final Map<Key, Long> pending = new HashMap<>();

  public InspectorProtocol.Document get(UUID target, String section, int page) {
    return pages.get(new Key(target, section, page));
  }

  public long known(UUID target, String section, int page) {
    var p = get(target, section, page);
    return p == null ? -1 : p.revision();
  }

  public void accept(InspectorProtocol.Document d) {
    var k = new Key(d.target(), d.section(), d.page());
    if (!d.unchanged() && d.error().isEmpty()) {
      pages.put(k, d);
      while (pages.size() > 64) pages.remove(pages.keySet().iterator().next());
    }
  }

  public boolean request(
      UUID target, String section, int page, long revision, long now, int interval) {
    var k = new Key(target, section, page);
    var p = pages.get(k);
    if (p != null && p.revision() == revision) return false;
    if (pending.containsKey(k) && now - pending.get(k) < interval) return false;
    pending.put(k, now);
    while (pending.size() > 64) pending.remove(pending.keySet().iterator().next());
    return true;
  }

  /** View parameters are outside the semantic section/page key. */
  public void invalidate(UUID target) {
    pages.keySet().removeIf(k -> k.target().equals(target));
    pending.keySet().removeIf(k -> k.target().equals(target));
  }

  public void clear() {
    pages.clear();
    pending.clear();
  }
}
