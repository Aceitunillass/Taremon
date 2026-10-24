package com.taremon.anchorlib.environment;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.*;

/** Legacy geometry API retained for compatibility; never used by the canonical environmental simulation. */
@Deprecated
public final class MarineColumnGrid implements EnvironmentalGrid {
  public static final int CELL_WIDTH = 4;
  private static final HorizontalCellLayout LAYOUT = new HorizontalCellLayout(CELL_WIDTH);
  private final GridScope scope;
  private final double centerX, centerZ;

  public MarineColumnGrid(GridScope scope, double centerX, double centerZ) {
    this.scope = java.util.Objects.requireNonNull(scope);
    if (!Double.isFinite(centerX) || !Double.isFinite(centerZ))
      throw new IllegalArgumentException();
    this.centerX = centerX;
    this.centerZ = centerZ;
  }

  public GridScope scope() {
    return scope;
  }

  public HorizontalCellLayout layout() {
    return LAYOUT;
  }

  public boolean containsWorld(double x, double z) {
    return (x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ) <= 900;
  }

  public boolean containsCell(long key) {
    // Half-open cell bounds: a tangency on the excluded upper edge belongs to the next cell.
    double minX = LAYOUT.minX(key),
        minZ = LAYOUT.minZ(key),
        maxX = LAYOUT.maxXExclusive(key),
        maxZ = LAYOUT.maxZExclusive(key);
    double x = Math.max(minX, Math.min(centerX, maxX)), z = Math.max(minZ, Math.min(centerZ, maxZ));
    double dx = x - centerX, dz = z - centerZ, distance = dx * dx + dz * dz;
    return distance < 900 || (distance == 900 && x < maxX && z < maxZ);
  }

  /** Y is an organism-position admission check, never part of cell identity. */
  public boolean containsPosition(double x, double y, double z, double centerY) {
    return (x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ) <= 900
        && Math.abs(y - centerY) <= 30;
  }
}
