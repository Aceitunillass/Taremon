package com.taremon.anchorlib.environment;

/** Three signed 21-bit coordinates in 63 bits; no boxing or allocation. */
public final class CellKey3D {
  public static final int MIN = -(1 << 20), MAX = (1 << 20) - 1;
  private static final long MASK = (1L << 21) - 1;

  private CellKey3D() {}

  public static long pack(int x, int y, int z) {
    check(x);
    check(y);
    check(z);
    return ((x & MASK) << 42) | ((y & MASK) << 21) | (z & MASK);
  }

  private static void check(int n) {
    if (n < MIN || n > MAX)
      throw new IllegalArgumentException("Cell coordinate exceeds signed 21-bit range");
  }

  private static int signed(long n) {
    int v = (int) (n & MASK);
    return v >= 1 << 20 ? v - (1 << 21) : v;
  }

  public static int x(long k) {
    return signed(k >>> 42);
  }

  public static int y(long k) {
    return signed(k >>> 21);
  }

  public static int z(long k) {
    return signed(k);
  }

  public static long neighbor(long k, int axis, int direction) {
    if (direction != -1 && direction != 1 || axis < 0 || axis > 2)
      throw new IllegalArgumentException();
    return pack(
        x(k) + (axis == 0 ? direction : 0),
        y(k) + (axis == 1 ? direction : 0),
        z(k) + (axis == 2 ? direction : 0));
  }
}
