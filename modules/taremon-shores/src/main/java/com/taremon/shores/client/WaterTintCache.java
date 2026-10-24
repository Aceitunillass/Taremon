package com.taremon.shores.client;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

/** Per-thread bounded RGB memoization; no ecological data, quantization or cross-thread mutable cache. */
final class WaterTintCache {
  private static volatile long epoch;
  private static final ThreadLocal<WaterTintCache> LOCAL =
      ThreadLocal.withInitial(WaterTintCache::new);
  private final Long2LongOpenHashMap values = new Long2LongOpenHashMap();
  private long version = Long.MIN_VALUE;

  static void invalidate() {
    epoch += 2;
  }

  static void beginUpdate() {
    epoch++;
  }

  static void endUpdate() {
    epoch++;
  }

  static WaterTintCache current() {
    var c = LOCAL.get();
    if (c.version != epoch) {
      c.values.clear();
      c.version = epoch;
    }
    return c;
  }

  boolean contains(long position, int base) {
    return (version & 1) == 0
        && version == epoch
        && values.containsKey(position)
        && (int) (values.get(position) >>> 32) == base;
  }

  int get(long position) {
    return (int) values.get(position);
  }

  void put(long position, int base, int result) {
    if ((version & 1) != 0 || version != epoch) return;
    if (values.size() >= 16384) values.clear();
    values.put(position, ((long) base << 32) | (result & 0xffffffffL));
  }

  int size() {
    return values.size();
  }
}
