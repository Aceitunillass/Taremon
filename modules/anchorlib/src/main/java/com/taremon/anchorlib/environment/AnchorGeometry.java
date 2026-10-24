package com.taremon.anchorlib.environment;

import java.util.*;

/** Immutable spatial indexing. Legacy order is byte-for-byte unchanged; cubes are y/x/z dense. */
public record AnchorGeometry(AnchorShape shape, int cellSize, int halfExtentCells) {
  public static final AnchorGeometry
      LEGACY = new AnchorGeometry(AnchorShape.LEGACY_CYLINDER, 3, 10),
      CUBE_75 = new AnchorGeometry(AnchorShape.CUBE, 3, 12),
      CUBE_93 = new AnchorGeometry(AnchorShape.CUBE, 3, 15);
  private static final long[] LEGACY_FOOTPRINT = legacyFootprint();
  private static final int[] LEGACY_INDICES = legacyIndices();

  public AnchorGeometry {
    Objects.requireNonNull(shape);
    if (cellSize != 3
        || halfExtentCells < 0
        || halfExtentCells > 15
        || shape == AnchorShape.LEGACY_CYLINDER && halfExtentCells != 10)
      throw new IllegalArgumentException("Unsupported bounded Anchor geometry");
  }

  private static long[] legacyFootprint() {
    var list = new ArrayList<Long>();
    for (int x = -10; x <= 10; x++)
      for (int z = -10; z <= 10; z++) if (legacyHorizontal(x, z)) list.add(CellKey3D.pack(x, 0, z));
    return list.stream().mapToLong(Long::longValue).toArray();
  }

  private static int[] legacyIndices() {
    int[] out = new int[441];
    Arrays.fill(out, -1);
    for (int i = 0; i < LEGACY_FOOTPRINT.length; i++) {
      long k = LEGACY_FOOTPRINT[i];
      out[(CellKey3D.x(k) + 10) * 21 + CellKey3D.z(k) + 10] = i;
    }
    return out;
  }

  private static boolean legacyHorizontal(int x, int z) {
    if (Math.abs(x) > 10 || Math.abs(z) > 10) return false;
    double dx = Math.max(Math.abs(x * 3) - 1.5, 0), dz = Math.max(Math.abs(z * 3) - 1.5, 0);
    return dx * dx + dz * dz <= 900;
  }

  public int axisCells() {
    return halfExtentCells * 2 + 1;
  }

  public int sideBlocks() {
    return axisCells() * 3;
  }

  public int minBlock() {
    return -halfExtentCells * 3 - 1;
  }

  public int maxBlockExclusive() {
    return halfExtentCells * 3 + 2;
  }

  public int horizontalCount() {
    return shape == AnchorShape.CUBE ? axisCells() * axisCells() : LEGACY_FOOTPRINT.length;
  }

  public int cellCount() {
    return horizontalCount() * axisCells();
  }

  public boolean horizontal(int x, int z) {
    return shape == AnchorShape.CUBE
        ? Math.abs((long) x) <= halfExtentCells && Math.abs((long) z) <= halfExtentCells
        : legacyHorizontal(x, z);
  }

  public int index(long key) {
    // Packed cells use only 63 bits. Outside sentinels must not alias (-1,-1,-1).
    if (key < 0) return -1;
    int x = CellKey3D.x(key), y = CellKey3D.y(key), z = CellKey3D.z(key);
    if (Math.abs((long) y) > halfExtentCells || !horizontal(x, z)) return -1;
    return (y + halfExtentCells) * horizontalCount()
        + (shape == AnchorShape.CUBE
            ? (x + halfExtentCells) * axisCells() + z + halfExtentCells
            : LEGACY_INDICES[(x + 10) * 21 + z + 10]);
  }

  public long keyAtIndex(int i) {
    if (i < 0 || i >= cellCount()) throw new IllegalArgumentException("Outside geometry index");
    int plane = i % horizontalCount(), y = i / horizontalCount() - halfExtentCells;
    if (shape == AnchorShape.CUBE)
      return CellKey3D.pack(
          plane / axisCells() - halfExtentCells, y, plane % axisCells() - halfExtentCells);
    long k = LEGACY_FOOTPRINT[plane];
    return CellKey3D.pack(CellKey3D.x(k), y, CellKey3D.z(k));
  }

  public boolean containsLocal(double x, double y, double z) {
    if (!Double.isFinite(x + y + z)
        || x < minBlock()
        || y < minBlock()
        || z < minBlock()
        || x >= maxBlockExclusive()
        || y >= maxBlockExclusive()
        || z >= maxBlockExclusive()) return false;
    return horizontal((int) Math.floor((x + 1) / 3), (int) Math.floor((z + 1) / 3));
  }

  public boolean contains(int ax, int ay, int az, double x, double y, double z) {
    return containsLocal(x - ax, y - ay, z - az);
  }

  /** Organism positions are Anchor-relative, with a bounded one-block support-border allowance. */
  public boolean validPosition(double x, double y, double z) {
    return Double.isFinite(x + y + z)
        && x >= minBlock() - 1
        && y >= minBlock() - 1
        && z >= minBlock() - 1
        && x <= maxBlockExclusive() + 1
        && y <= maxBlockExclusive() + 1
        && z <= maxBlockExclusive() + 1;
  }

  public static boolean overlaps(
      AnchorGeometry a, int ax, int ay, int az, AnchorGeometry b, int bx, int by, int bz) {
    if ((long) ay + a.maxBlockExclusive() <= (long) by + b.minBlock()
        || (long) by + b.maxBlockExclusive() <= (long) ay + a.minBlock()) return false;
    if (a.shape == AnchorShape.CUBE && b.shape == AnchorShape.CUBE)
      return (long) ax + a.minBlock() < (long) bx + b.maxBlockExclusive()
          && (long) bx + b.minBlock() < (long) ax + a.maxBlockExclusive()
          && (long) az + a.minBlock() < (long) bz + b.maxBlockExclusive()
          && (long) bz + b.minBlock() < (long) az + a.maxBlockExclusive();
    for (int i = 0; i < a.horizontalCount(); i++) {
      long k = a.keyAtIndex(i);
      long x = (long) ax + 3 * CellKey3D.x(k) - 1, z = (long) az + 3 * CellKey3D.z(k) - 1;
      int minX = (int) Math.floorDiv(x - bx + 1, 3),
          maxX = (int) Math.floorDiv(x + 2 - bx + 1, 3),
          minZ = (int) Math.floorDiv(z - bz + 1, 3),
          maxZ = (int) Math.floorDiv(z + 2 - bz + 1, 3);
      for (int X = minX; X <= maxX; X++)
        for (int Z = minZ; Z <= maxZ; Z++) if (b.horizontal(X, Z)) return true;
    }
    return false;
  }
}
