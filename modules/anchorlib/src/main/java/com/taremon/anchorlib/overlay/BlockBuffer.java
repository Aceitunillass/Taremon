package com.taremon.anchorlib.overlay;

import it.unimi.dsi.fastutil.ints.*;
import java.util.Arrays;

/** Sparse 24-bit relative block index + complete unsigned category mask. Zero is deletion. */
public final class BlockBuffer {
  private final int limit;
  private final Int2ByteOpenHashMap values;

  public BlockBuffer(int limit) {
    if (limit <= 0 || limit > BlockBox.MAX_BLOCKS) throw new IllegalArgumentException();
    this.limit = limit;
    values = new Int2ByteOpenHashMap();
  }

  private BlockBuffer(int limit, Int2ByteOpenHashMap values) {
    this.limit = limit;
    this.values = values;
  }

  public boolean sameData(BlockBuffer other) {
    return other != null && limit == other.limit && values.equals(other.values);
  }

  public int limit() {
    return limit;
  }

  public int size() {
    return values.size();
  }

  public int mask(int index) {
    return values.get(index) & 255;
  }

  public void set(int i, int mask) {
    if (i < 0 || i >= limit || mask < 0 || mask > 255) throw new IllegalArgumentException();
    if (mask == 0) values.remove(i);
    else values.put(i, (byte) mask);
  }

  public BlockBuffer copy() {
    return new BlockBuffer(limit, values.clone());
  }

  public int[] indices() {
    int[] indices = values.keySet().toIntArray();
    Arrays.sort(indices);
    return indices;
  }

  public byte[] full() {
    int[] indices = indices();
    byte[] data = new byte[indices.length * 4];
    int p = 0;
    for (int i : indices) {
      write(data, p, i, mask(i));
      p += 4;
    }
    return data;
  }

  private static void write(byte[] data, int p, int index, int mask) {
    data[p] = (byte) (index >>> 16);
    data[p + 1] = (byte) (index >>> 8);
    data[p + 2] = (byte) index;
    data[p + 3] = (byte) mask;
  }

  public static BlockBuffer full(int limit, byte[] data) {
    return apply(new BlockBuffer(limit), data);
  }

  public static BlockBuffer apply(BlockBuffer before, byte[] data) {
    if (data.length % 4 != 0 || data.length > before.limit * 4)
      throw new IllegalArgumentException();
    var out = before.copy();
    for (int p = 0; p < data.length; p += 4) {
      int i = (data[p] & 255) << 16 | (data[p + 1] & 255) << 8 | data[p + 2] & 255;
      out.set(i, data[p + 3] & 255);
    }
    return out;
  }

  public byte[] delta(BlockBuffer before) {
    if (limit != before.limit) throw new IllegalArgumentException();
    var union = new IntOpenHashSet(values.keySet());
    union.addAll(before.values.keySet());
    int[] keys = union.toIntArray();
    Arrays.sort(keys);
    byte[] tmp = new byte[keys.length * 4];
    int size = 0;
    for (int i : keys)
      if (mask(i) != before.mask(i)) {
        write(tmp, size, i, mask(i));
        size += 4;
      }
    return size == 0 ? null : Arrays.copyOf(tmp, size);
  }
}
