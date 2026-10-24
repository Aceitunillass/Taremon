package com.taremon.anchorlib.environment;

import java.util.function.LongConsumer;

public interface EnvironmentalGrid3D extends CellRegion {
  CellLayout3D layout();

  default boolean containsWorld(double x, double y, double z) {
    var cells = layout();
    int cx = cells.coordinateOrOutside(x, cells.originX());
    if (cx == CellLayout3D.OUTSIDE) return false;
    int cy = cells.coordinateOrOutside(y, cells.originY());
    if (cy == CellLayout3D.OUTSIDE) return false;
    int cz = cells.coordinateOrOutside(z, cells.originZ());
    if (cz == CellLayout3D.OUTSIDE) return false;
    return containsCell(CellKey3D.pack(cx, cy, cz));
  }

  default long cellAt(double x, double y, double z) {
    long k = layout().keyAt(x, y, z);
    if (!containsCell(k)) throw new IllegalArgumentException("Outside volume");
    return k;
  }

  default int visitCells(
      int minX,
      int minY,
      int minZ,
      int maxX,
      int maxY,
      int maxZ,
      int budget,
      LongConsumer visitor) {
    if (budget < 0 || budget > 65536) throw new IllegalArgumentException();
    int seen = 0;
    for (long x = minX; x <= maxX && seen < budget; x++)
      for (long y = minY; y <= maxY && seen < budget; y++)
        for (long z = minZ; z <= maxZ && seen < budget; z++) {
          seen++;
          long k = CellKey3D.pack((int) x, (int) y, (int) z);
          if (containsCell(k)) visitor.accept(k);
        }
    return seen;
  }
}
