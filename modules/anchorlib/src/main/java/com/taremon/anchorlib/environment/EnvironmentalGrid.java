package com.taremon.anchorlib.environment;

import java.util.function.LongConsumer;

/** Geometry is read-only. No Minecraft Level, per-cell tick, implicit chunk access or biological fields. */
public interface EnvironmentalGrid extends CellRegion {
  GridScope scope();

  HorizontalCellLayout layout();

  boolean containsWorld(double x, double z);

  /** True if the cell intersects the horizontal region, including partially covered edge cells. */
  boolean containsCell(long key);

  default long cellAt(double x, double z) {
    if (!containsWorld(x, z)) throw new IllegalArgumentException("Outside grid region");
    return layout().keyAt(x, z);
  }

  /** Explicit bounded query; every examined candidate counts toward the budget, including rejected cells. */
  default int visitCells(int minX, int minZ, int maxX, int maxZ, int budget, LongConsumer visitor) {
    if (budget < 0 || budget > 4096) throw new IllegalArgumentException("Budget must be 0..4096");
    int examined = 0;
    for (long x = minX; x <= maxX && examined < budget; x++)
      for (long z = minZ; z <= maxZ && examined < budget; z++) {
        examined++;
        long key = HorizontalCellLayout.pack((int) x, (int) z);
        if (containsCell(key)) visitor.accept(key);
      }
    return examined;
  }
}
