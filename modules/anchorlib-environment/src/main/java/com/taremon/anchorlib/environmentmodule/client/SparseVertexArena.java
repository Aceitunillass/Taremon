package com.taremon.anchorlib.environmentmodule.client;

import java.nio.ByteBuffer;
import java.util.*;
import org.lwjgl.system.MemoryUtil;

/** Stable quad addresses. Only changed blocks are copied; removed addresses are recycled. */
final class SparseVertexArena implements AutoCloseable {
  static final int QUAD_BYTES = 112;

  static final class Entry {
    int quad, capacity, bytes, seen;
    long revision;
  }

  private final ArrayList<Entry> entries = new ArrayList<>();
  private final Map<Integer, ArrayDeque<Integer>> free = new HashMap<>();
  private ByteBuffer bytes = MemoryUtil.memCalloc(QUAD_BYTES * 512);
  private int generation, usedQuads;
  long revision, copiedBytes;

  void begin() {
    generation++;
    copiedBytes = 0;
  }

  Entry put(Entry e, byte[] data, int size, boolean changed) {
    if (e == null) {
      e = new Entry();
      entries.add(e);
      changed = true;
    }
    int needed = Math.max(1, (size + QUAD_BYTES - 1) / QUAD_BYTES);
    if (e.capacity < needed) {
      if (e.capacity != 0) release(e);
      int cap = 1;
      while (cap < needed) cap *= 2;
      e.capacity = cap;
      var bin = free.get(cap);
      e.quad = bin != null && !bin.isEmpty() ? bin.removeFirst() : usedQuads;
      if (e.quad == usedQuads) usedQuads += cap;
      grow(usedQuads * QUAD_BYTES);
      changed = true;
    }
    e.seen = generation;
    if (changed) {
      bytes.position(e.quad * QUAD_BYTES);
      bytes.put(data, 0, size);
      e.bytes = size;
      e.revision = ++revision;
      copiedBytes += size;
    }
    return e;
  }

  void finish() {
    for (int i = entries.size() - 1; i >= 0; i--) {
      var e = entries.get(i);
      if (e.seen != generation) {
        release(e);
        int last = entries.size() - 1;
        entries.set(i, entries.get(last));
        entries.remove(last);
      }
    }
  }

  private void release(Entry e) {
    free.computeIfAbsent(e.capacity, k -> new ArrayDeque<>()).add(e.quad);
  }

  private void grow(int needed) {
    if (needed <= bytes.capacity()) return;
    int size = bytes.capacity();
    while (size < needed) size *= 2;
    var next = MemoryUtil.memCalloc(size);
    var source = bytes.duplicate();
    source.clear();
    next.put(source);
    MemoryUtil.memFree(bytes);
    bytes = next;
  }

  ByteBuffer snapshot() {
    var b = bytes.duplicate();
    b.position(0);
    b.limit(usedQuads * QUAD_BYTES);
    return b;
  }

  Collection<Entry> entries() {
    return entries;
  }

  int usedBytes() {
    return usedQuads * QUAD_BYTES;
  }

  int size() {
    return entries.size();
  }

  @Override
  public void close() {
    entries.clear();
    free.clear();
    if (bytes != null) {
      MemoryUtil.memFree(bytes);
      bytes = null;
    }
    usedQuads = 0;
  }
}
