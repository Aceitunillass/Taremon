package com.taremon.anchorlib.environment;

/** Odd-sized cells with a real central block, relative to a consumer's origin. */
public record CellLayout3D(int size, int originX, int originY, int originZ) {
  public CellLayout3D {
    if (size <= 0 || (size & 1) == 0)
      throw new IllegalArgumentException("Positive odd size required");
  }

  public int half() {
    return size / 2;
  }

  /** Sentinel outside the signed 21-bit cell range. */
  public static final int OUTSIDE = Integer.MIN_VALUE;

  /** Nonthrowing conversion for membership queries at arbitrary world positions. */
  public int coordinateOrOutside(double world, int origin) {
    if (!Double.isFinite(world) || world < Integer.MIN_VALUE || world > Integer.MAX_VALUE)
      return OUTSIDE;
    long n = Math.floorDiv((long) Math.floor(world) - origin + half(), size);
    return n < CellKey3D.MIN || n > CellKey3D.MAX ? OUTSIDE : (int) n;
  }

  public int coordinate(double world, int origin) {
    int n = coordinateOrOutside(world, origin);
    if (n == OUTSIDE) throw new IllegalArgumentException();
    return n;
  }

  public long keyAt(double x, double y, double z) {
    return CellKey3D.pack(coordinate(x, originX), coordinate(y, originY), coordinate(z, originZ));
  }

  public long minX(long k) {
    return (long) originX + (long) size * CellKey3D.x(k) - half();
  }

  public long minY(long k) {
    return (long) originY + (long) size * CellKey3D.y(k) - half();
  }

  public long minZ(long k) {
    return (long) originZ + (long) size * CellKey3D.z(k) - half();
  }

  public double centerY(long k) {
    return originY + (long) size * CellKey3D.y(k) + .5;
  }
}
