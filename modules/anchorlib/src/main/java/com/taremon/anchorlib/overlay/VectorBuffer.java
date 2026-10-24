package com.taremon.anchorlib.overlay;

import java.util.*;

/** XYZ signed 16-bit components plus unsigned 16-bit color scalar and availability mask. */
public final class VectorBuffer {
  private final int count;
  private final byte[] data, mask;

  public VectorBuffer(int count) {
    if (count <= 0 || count > 65536) throw new IllegalArgumentException();
    this.count = count;
    data = new byte[count * 8];
    mask = new byte[(count + 7) / 8];
  }

  public boolean sameData(VectorBuffer other) {
    return other != null
        && count == other.count
        && Arrays.equals(data, other.data)
        && Arrays.equals(mask, other.mask);
  }

  public boolean sameCell(int i, VectorBuffer other) {
    if (other == null || i >= other.count || available(i) != other.available(i)) return false;
    for (int p = i * 8; p < i * 8 + 8; p++) if (data[p] != other.data[p]) return false;
    return true;
  }

  public VectorBuffer copy() {
    var out = new VectorBuffer(count);
    System.arraycopy(mask, 0, out.mask, 0, mask.length);
    System.arraycopy(data, 0, out.data, 0, data.length);
    return out;
  }

  public int count() {
    return count;
  }

  public int fullBytes() {
    return mask.length + data.length;
  }

  public boolean available(int i) {
    check(i);
    return (mask[i >>> 3] & (1 << (i & 7))) != 0;
  }

  private void check(int i) {
    if (i < 0 || i >= count) throw new IllegalArgumentException();
  }

  private void put(int i, int field, int value) {
    int p = i * 8 + field * 2;
    data[p] = (byte) (value >>> 8);
    data[p + 1] = (byte) value;
  }

  private int get(int i, int field) {
    check(i);
    int p = i * 8 + field * 2;
    return ((data[p] & 255) << 8) | (data[p + 1] & 255);
  }

  public double component(int i, int axis) {
    if (axis < 0 || axis > 2) throw new IllegalArgumentException();
    return (short) get(i, axis) / 32767.;
  }

  public double temperature(int i) {
    return get(i, 3) / 65535.;
  }

  public void set(int i, VectorMetric.Value v) {
    check(i);
    if (v.available()) {
      mask[i >>> 3] |= (byte) (1 << (i & 7));
      double[] xyz = {v.x(), v.y(), v.z()};
      for (int axis = 0; axis < 3; axis++)
        put(i, axis, (int) Math.round(Math.max(-1, Math.min(1, xyz[axis])) * 32767));
      put(i, 3, (int) Math.round(Math.max(0, Math.min(1, v.temperature())) * 65535));
    } else {
      mask[i >>> 3] &= (byte) ~(1 << (i & 7));
      Arrays.fill(data, i * 8, i * 8 + 8, (byte) 0);
    }
  }

  public byte[] full() {
    byte[] out = new byte[fullBytes()];
    System.arraycopy(mask, 0, out, 0, mask.length);
    System.arraycopy(data, 0, out, mask.length, data.length);
    return out;
  }

  public static VectorBuffer full(int count, byte[] bytes) {
    var out = new VectorBuffer(count);
    if (bytes.length != out.fullBytes()) throw new IllegalArgumentException();
    System.arraycopy(bytes, 0, out.mask, 0, out.mask.length);
    System.arraycopy(bytes, out.mask.length, out.data, 0, out.data.length);
    return out;
  }

  public byte[] delta(VectorBuffer before) {
    if (before.count != count) throw new IllegalArgumentException();
    byte[] out = new byte[count * 11];
    int p = 0;
    for (int i = 0; i < count; i++) {
      boolean different = available(i) != before.available(i);
      for (int j = 0; j < 8; j++) different |= data[i * 8 + j] != before.data[i * 8 + j];
      if (!different) continue;
      out[p++] = (byte) (i >>> 8);
      out[p++] = (byte) i;
      out[p++] = (byte) (available(i) ? 1 : 0);
      System.arraycopy(data, i * 8, out, p, 8);
      p += 8;
    }
    return p == 0 ? null : Arrays.copyOf(out, p);
  }

  public static VectorBuffer apply(VectorBuffer before, byte[] bytes) {
    if (before == null || bytes.length % 11 != 0 || bytes.length > before.count * 11)
      throw new IllegalArgumentException();
    var out = before.copy();
    for (int p = 0; p < bytes.length; p += 11) {
      int i = ((bytes[p] & 255) << 8) | (bytes[p + 1] & 255);
      out.check(i);
      if (bytes[p + 2] != 0 && bytes[p + 2] != 1) throw new IllegalArgumentException();
      if (bytes[p + 2] == 1) out.mask[i >>> 3] |= (byte) (1 << (i & 7));
      else out.mask[i >>> 3] &= (byte) ~(1 << (i & 7));
      System.arraycopy(bytes, p + 3, out.data, i * 8, 8);
    }
    return out;
  }
}
