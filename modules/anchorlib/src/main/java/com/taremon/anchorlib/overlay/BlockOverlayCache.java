package com.taremon.anchorlib.overlay;

import java.util.BitSet;
import java.util.function.*;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;

/** Initial bounded survey, then only queued invalidations. No world or chunk APIs here. */
public final class BlockOverlayCache {
  public static final int UNAVAILABLE = -1;
  private final BlockBox box;
  private final IntPredicate contains;
  private final IntUnaryOperator provider;
  private final int allowedMask;
  private final BlockBuffer values;
  private final BitSet visited = new BitSet();
  private final IntLinkedOpenHashSet dirty = new IntLinkedOpenHashSet();
  private int cursor, visitedCount, tickReads;
  private long budgetTick = Long.MIN_VALUE, revision, reads;
  private BlockBuffer snapshot;

  public BlockOverlayCache(
      BlockBox box, IntPredicate contains, IntUnaryOperator provider, int allowedMask) {
    if (allowedMask <= 0 || allowedMask > 255) throw new IllegalArgumentException();
    this.box = box;
    this.contains = contains;
    this.provider = provider;
    this.allowedMask = allowedMask;
    values = new BlockBuffer(box.count());
  }

  public int warm(long tick, int budget) {
    if (budget < 0 || budget > 8192) throw new IllegalArgumentException();
    if (tick != budgetTick) {
      budgetTick = tick;
      tickReads = 0;
    }
    int used = 0;
    while (tickReads < budget && (cursor < box.count() || !dirty.isEmpty())) {
      int i = cursor < box.count() ? cursor++ : dirty.removeFirstInt();
      if (!contains.test(i)) continue;
      int mask = provider.applyAsInt(i);
      tickReads++;
      used++;
      reads++;
      if (mask == UNAVAILABLE) {
        dirty.add(i);
        break;
      }
      if (mask < 0 || (mask & ~allowedMask) != 0)
        throw new IllegalArgumentException("Unregistered category bit");
      dirty.remove(i);
      if (!visited.get(i)) {
        visited.set(i);
        visitedCount++;
        revision++;
      }
      if (values.mask(i) != mask) {
        values.set(i, mask);
        revision++;
        snapshot = null;
      }
    }
    return used;
  }

  public void invalidate(int x, int y, int z) {
    int i = box.index(x, y, z);
    if (i >= 0 && visited.get(i) && contains.test(i)) dirty.add(i);
  }

  public void invalidateColumnRange(int minX, int minZ, int maxX, int maxZ) {
    for (int x = Math.max(minX, box.minX()); x <= Math.min(maxX, box.minX() + box.sizeX() - 1); x++)
      for (int z = Math.max(minZ, box.minZ());
          z <= Math.min(maxZ, box.minZ() + box.sizeZ() - 1);
          z++) for (int y = box.minY(); y < box.minY() + box.sizeY(); y++) invalidate(x, y, z);
  }

  public void invalidateAll() {
    for (int i = visited.nextSetBit(0); i >= 0; i = visited.nextSetBit(i + 1)) dirty.add(i);
  }

  public boolean complete() {
    return cursor == box.count() && dirty.isEmpty();
  }

  public int processed() {
    return cursor;
  }

  public int pending() {
    return dirty.size();
  }

  public int visited() {
    return visitedCount;
  }

  public long revision() {
    return revision;
  }

  public long reads() {
    return reads;
  }

  public int readsThisTick() {
    return tickReads;
  }

  public BlockBuffer snapshot() {
    if (snapshot == null) snapshot = values.copy();
    return snapshot.copy();
  }
}
