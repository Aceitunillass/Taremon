package com.taremon.anchorlib.environment;

/** Horizontal coordinates only. Conversion/packing uses primitives and never creates cell state. */
public final class HorizontalCellLayout {
  private final int width;

  public HorizontalCellLayout(int width) {
    if (width <= 0) throw new IllegalArgumentException("Cell width must be positive");
    this.width = width;
  }

  public int width() {
    return width;
  }

  public int coordinate(int worldBlock) {
    return Math.floorDiv(worldBlock, width);
  }

  public int coordinate(double world) {
    if (!Double.isFinite(world)
        || world < Integer.MIN_VALUE
        || world >= ((double) Integer.MAX_VALUE + 1))
      throw new IllegalArgumentException("Invalid world coordinate");
    return coordinate((int) Math.floor(world));
  }

  public long keyAt(int worldX, int worldZ) {
    return pack(coordinate(worldX), coordinate(worldZ));
  }

  public long keyAt(double worldX, double worldZ) {
    return pack(coordinate(worldX), coordinate(worldZ));
  }

  public static long pack(int x, int z) {
    return ((long) x << 32) | (z & 0xffffffffL);
  }

  public static int x(long key) {
    return (int) (key >> 32);
  }

  public static int z(long key) {
    return (int) key;
  }

  public long minX(long key) {
    return (long) x(key) * width;
  }

  public long minZ(long key) {
    return (long) z(key) * width;
  }

  public long maxXExclusive(long key) {
    return minX(key) + width;
  }

  public long maxZExclusive(long key) {
    return minZ(key) + width;
  }
}
