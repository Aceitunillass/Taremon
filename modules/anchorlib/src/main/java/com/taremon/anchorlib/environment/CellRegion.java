package com.taremon.anchorlib.environment;

/** Generic scope and membership shared by legacy and volume geometries. */
public interface CellRegion {
  GridScope scope();

  boolean containsCell(long key);
}
