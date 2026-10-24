package com.taremon.anchorlib.overlay;

import com.taremon.anchorlib.environment.CellKey3D;

/** Consumer supplied indexed shape, layout and render bounds. */
public final class OverlayGeometry {
  private final BlockBox box;
  private final int cellSize;
  private final long[] keys;

  public OverlayGeometry(BlockBox box, int cellSize, long[] keys) {
    this.box = java.util.Objects.requireNonNull(box);
    if (cellSize <= 0 || cellSize > 63 || keys.length > 65536) throw new IllegalArgumentException();
    this.cellSize = cellSize;
    this.keys = keys.clone();
    var seen = new java.util.HashSet<Long>();
    for (long k : keys) {
      double x = (double) CellKey3D.x(k) * cellSize,
          y = (double) CellKey3D.y(k) * cellSize,
          z = (double) CellKey3D.z(k) * cellSize;
      double half = cellSize / 2.0;
      if (!seen.add(k)
          || x + .5 - half < box.minX()
          || x + .5 + half > box.minX() + box.sizeX()
          || y + .5 - half < box.minY()
          || y + .5 + half > box.minY() + box.sizeY()
          || z + .5 - half < box.minZ()
          || z + .5 + half > box.minZ() + box.sizeZ())
        throw new IllegalArgumentException("Cells must fit declared bounds");
    }
  }

  public BlockBox box() {
    return box;
  }

  public int cellSize() {
    return cellSize;
  }

  public int count() {
    return keys.length;
  }

  public long key(int i) {
    return keys[i];
  }

  public long[] keys() {
    return keys.clone();
  }

  @Override
  public boolean equals(Object o) {
    return this == o
        || o instanceof OverlayGeometry g
            && cellSize == g.cellSize
            && box.equals(g.box)
            && java.util.Arrays.equals(keys, g.keys);
  }

  @Override
  public int hashCode() {
    return java.util.Objects.hash(box, cellSize, java.util.Arrays.hashCode(keys));
  }
}
