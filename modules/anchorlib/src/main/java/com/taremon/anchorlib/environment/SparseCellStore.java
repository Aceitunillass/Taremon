package com.taremon.anchorlib.environment;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Objects;
import java.util.function.LongFunction;
import java.util.function.LongConsumer;

/** Optional future dynamic state, scoped to one grid. Server-thread confined, explicitly materialized. */
public final class SparseCellStore<S> {
  private final CellRegion grid;
  private final int capacity;
  private final Long2ObjectOpenHashMap<S> states = new Long2ObjectOpenHashMap<>();
  private final LongOpenHashSet dirty = new LongOpenHashSet();

  public SparseCellStore(EnvironmentalGrid grid, int capacity) {
    this((CellRegion) grid, capacity);
  }

  public SparseCellStore(CellRegion grid, int capacity) {
    this.grid = Objects.requireNonNull(grid);
    if (capacity < 0) throw new IllegalArgumentException();
    this.capacity = capacity;
  }

  public GridScope scope() {
    return grid.scope();
  }

  public S get(long key) {
    return states.get(key);
  }

  public int size() {
    return states.size();
  }

  public int dirtyCount() {
    return dirty.size();
  }

  public S materialize(long key, LongFunction<? extends S> factory) {
    if (!grid.containsCell(key)) throw new IllegalArgumentException("Outside grid region");
    S current = states.get(key);
    if (current != null) return current;
    if (states.size() >= capacity) throw new IllegalStateException("Cell-state capacity reached");
    requireDirtyCapacity(key);
    S value = Objects.requireNonNull(factory.apply(key));
    states.put(key, value);
    dirty.add(key);
    return value;
  }

  private void requireDirtyCapacity(long key) {
    if (!dirty.contains(key) && dirty.size() >= capacity)
      throw new IllegalStateException("Drain dirty keys before further changes");
  }

  public void markDirty(long key) {
    if (states.containsKey(key)) {
      requireDirtyCapacity(key);
      dirty.add(key);
    }
  }

  public boolean remove(long key) {
    if (!states.containsKey(key)) return false;
    requireDirtyCapacity(key);
    states.remove(key);
    dirty.add(key);
    return true;
  }

  /** Snapshot hook for future versioned persistence. No codec or environmental mechanics are invented here. */
  public void visitStored(int budget, java.util.function.BiConsumer<Long, S> visitor) {
    if (budget < 0 || budget > 65536) throw new IllegalArgumentException();
    var it = states.long2ObjectEntrySet().fastIterator();
    int seen = 0;
    while (it.hasNext() && seen++ < budget) {
      var e = it.next();
      visitor.accept(e.getLongKey(), e.getValue());
    }
  }

  /** Dirty keys include removals; a future writer can encode tombstones when get(key)==null. */
  public int drainDirty(int budget, LongConsumer consumer) {
    if (budget < 0 || budget > 65536) throw new IllegalArgumentException();
    var it = dirty.iterator();
    int count = 0;
    while (it.hasNext() && count < budget) {
      long key = it.nextLong();
      consumer.accept(key);
      it.remove();
      count++;
    }
    return count;
  }
}
