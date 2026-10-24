package com.taremon.shores.biology;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.function.IntPredicate;
import java.util.function.IntBinaryOperator;

/** One solver invocation only. Stocks are deliberately never memoized. */
final class TransportValidationCache {
  private final IntPredicate water;
  private final IntBinaryOperator edge;
  private final Int2ByteOpenHashMap aquatic = new Int2ByteOpenHashMap();
  private final Int2IntOpenHashMap neighbors = new Int2IntOpenHashMap();
  private boolean active, fresh;
  long waterReads, edgeReads;

  TransportValidationCache(IntPredicate water, IntBinaryOperator edge) {
    this.water = water;
    this.edge = edge;
    neighbors.defaultReturnValue(Integer.MIN_VALUE);
  }

  void begin() {
    active = true;
    fresh = false;
  }

  private void prepare() {
    if (!fresh) {
      aquatic.clear();
      neighbors.clear();
      fresh = true;
    }
  }

  void end() {
    active = false;
  }

  boolean aquatic(int index) {
    if (!active) {
      waterReads++;
      return water.test(index);
    }
    prepare();
    byte result = aquatic.get(index);
    if (result == 0) {
      waterReads++;
      result = (byte) (water.test(index) ? 1 : -1);
      aquatic.put(index, result);
    }
    return result > 0;
  }

  int neighbor(int index, int face) {
    if (!active) {
      edgeReads++;
      return edge.applyAsInt(index, face);
    }
    prepare();
    int key = index * 6 + face, result = neighbors.get(key);
    if (result == Integer.MIN_VALUE) {
      edgeReads++;
      result = edge.applyAsInt(index, face);
      neighbors.put(key, result);
    }
    return result;
  }
}
