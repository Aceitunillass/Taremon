package com.taremon.anchorlib.overlay;

import java.util.Arrays;

/** Presentation values with explicit availability. Existing metrics keep 8 bits; subtle fields can opt into 16. */
public final class ScalarBuffer {
  private final int[] values;
  private final byte[] mask;
  private final int bits;

  public ScalarBuffer(int count) {
    this(count, 8);
  }

  public ScalarBuffer(int count, int bits) {
    if (count <= 0 || count > 65536 || bits != 8 && bits != 16)
      throw new IllegalArgumentException();
    this.bits = bits;
    values = new int[count];
    mask = new byte[(count + 7) / 8];
  }

  public boolean sameData(ScalarBuffer other) {
    return other != null
        && bits == other.bits
        && Arrays.equals(values, other.values)
        && Arrays.equals(mask, other.mask);
  }

  public boolean sameCell(int i, ScalarBuffer other) {
    return other != null
        && bits == other.bits
        && i < other.count()
        && available(i) == other.available(i)
        && value(i) == other.value(i);
  }

  public int count() {
    return values.length;
  }

  public int bits() {
    return bits;
  }

  public int maximum() {
    return (1 << bits) - 1;
  }

  public int fullBytes() {
    return count() * (bits / 8) + mask.length;
  }

  public boolean available(int i) {
    check(i);
    return (mask[i >>> 3] & (1 << (i & 7))) != 0;
  }

  public int value(int i) {
    check(i);
    return values[i];
  }

  private void check(int i) {
    if (i < 0 || i >= count()) throw new IllegalArgumentException();
  }

  public void set(int i, boolean available, double normalized) {
    check(i);
    if (available) {
      if (!Double.isFinite(normalized)) throw new IllegalArgumentException();
      mask[i >>> 3] |= (byte) (1 << (i & 7));
      values[i] = (int) Math.round(Math.max(0, Math.min(1, normalized)) * maximum());
    } else {
      mask[i >>> 3] &= (byte) ~(1 << (i & 7));
      values[i] = 0;
    }
  }

  public byte[] full() {
    byte[] out = new byte[fullBytes()];
    System.arraycopy(mask, 0, out, 0, mask.length);
    int p = mask.length;
    for (int v : values) {
      if (bits == 16) out[p++] = (byte) (v >>> 8);
      out[p++] = (byte) v;
    }
    return out;
  }

  public static ScalarBuffer full(int count, byte[] data) {
    return full(count, data, 8);
  }

  public static ScalarBuffer full(int count, byte[] data, int bits) {
    var out = new ScalarBuffer(count, bits);
    if (data.length != out.fullBytes()) throw new IllegalArgumentException();
    System.arraycopy(data, 0, out.mask, 0, out.mask.length);
    int p = out.mask.length;
    for (int i = 0; i < count; i++) {
      int value = bits == 16 ? (data[p++] & 255) << 8 : 0;
      out.values[i] = value | (data[p++] & 255);
    }
    return out;
  }

  public byte[] delta(ScalarBuffer before) {
    if (before.count() != count() || before.bits != bits) throw new IllegalArgumentException();
    byte[] tmp = new byte[count() * (3 + bits / 8)];
    int size = 0;
    for (int i = 0; i < count(); i++)
      if (values[i] != before.values[i] || available(i) != before.available(i)) {
        tmp[size++] = (byte) (i >>> 8);
        tmp[size++] = (byte) i;
        tmp[size++] = (byte) (available(i) ? 1 : 0);
        if (bits == 16) tmp[size++] = (byte) (values[i] >>> 8);
        tmp[size++] = (byte) values[i];
      }
    return size == 0 ? null : Arrays.copyOf(tmp, size);
  }

  public static ScalarBuffer apply(ScalarBuffer before, byte[] data) {
    if (before == null) throw new IllegalArgumentException();
    int stride = 3 + before.bits / 8;
    if (data.length % stride != 0 || data.length > before.count() * stride)
      throw new IllegalArgumentException();
    var out = new ScalarBuffer(before.count(), before.bits);
    System.arraycopy(before.values, 0, out.values, 0, out.count());
    System.arraycopy(before.mask, 0, out.mask, 0, out.mask.length);
    for (int p = 0; p < data.length; p += stride) {
      int i = ((data[p] & 255) << 8) | (data[p + 1] & 255);
      if (i >= before.count() || data[p + 2] != 0 && data[p + 2] != 1)
        throw new IllegalArgumentException();
      int v =
          before.bits == 16 ? ((data[p + 3] & 255) << 8) | (data[p + 4] & 255) : data[p + 3] & 255;
      out.set(i, data[p + 2] == 1, v / (double) out.maximum());
    }
    return out;
  }
}
