package com.taremon.anchorlib.environment;

/** Per-Anchor geometry with complete 3x3x3 cells. Legacy static methods retain their original order. */
public final class MarineCellGrid implements EnvironmentalGrid3D {
  public static final int SIZE = 3, MIN = -10, MAX = 10, LAYERS = 21;
  private final GridScope scope;
  private final CellLayout3D layout;
  private final AnchorGeometry geometry;

  public MarineCellGrid(GridScope scope, int x, int y, int z) {
    this(scope, x, y, z, AnchorGeometry.LEGACY);
  }

  public MarineCellGrid(GridScope scope, int x, int y, int z, AnchorGeometry geometry) {
    this.scope = java.util.Objects.requireNonNull(scope);
    this.geometry = java.util.Objects.requireNonNull(geometry);
    layout = new CellLayout3D(3, x, y, z);
  }

  public GridScope scope() {
    return scope;
  }

  public CellLayout3D layout() {
    return layout;
  }

  public AnchorGeometry geometry() {
    return geometry;
  }

  public int count() {
    return geometry.cellCount();
  }

  public int cellIndex(long key) {
    return geometry.index(key);
  }

  public long cellKey(int index) {
    return geometry.keyAtIndex(index);
  }

  public boolean containsCell(long key) {
    return cellIndex(key) >= 0;
  }

  public static boolean horizontal(int x, int z) {
    return AnchorGeometry.LEGACY.horizontal(x, z);
  }

  public static int horizontalCount() {
    return AnchorGeometry.LEGACY.horizontalCount();
  }

  public static int cellCount() {
    return AnchorGeometry.LEGACY.cellCount();
  }

  public static int index(long key) {
    return AnchorGeometry.LEGACY.index(key);
  }

  public static long keyAtIndex(int i) {
    return AnchorGeometry.LEGACY.keyAtIndex(i);
  }

  public static boolean contains(int ax, int ay, int az, double x, double y, double z) {
    return AnchorGeometry.LEGACY.contains(ax, ay, az, x, y, z);
  }

  public static boolean overlaps(int ax, int ay, int az, int bx, int by, int bz) {
    return AnchorGeometry.overlaps(
        AnchorGeometry.LEGACY, ax, ay, az, AnchorGeometry.LEGACY, bx, by, bz);
  }
}
