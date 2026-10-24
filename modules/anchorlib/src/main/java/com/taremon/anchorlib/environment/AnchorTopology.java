package com.taremon.anchorlib.environment;

/** Immutable geometric connectivity; wet masks and loaded state are still evaluated live. */
public final class AnchorTopology {
  private static final java.util.Map<AnchorGeometry, AnchorTopology> SHARED =
      new java.util.concurrent.ConcurrentHashMap<>();

  public static AnchorTopology of(AnchorGeometry g) {
    return SHARED.computeIfAbsent(g, AnchorTopology::new);
  }

  private final long[] keys;
  private final int[] neighbors;

  public AnchorTopology(AnchorGeometry geometry) {
    keys = new long[geometry.cellCount()];
    neighbors = new int[keys.length * 6];
    for (int i = 0; i < keys.length; i++) {
      keys[i] = geometry.keyAtIndex(i);
      for (int face = 0; face < 6; face++)
        neighbors[i * 6 + face] =
            geometry.index(CellKey3D.neighbor(keys[i], face / 2, face % 2 == 0 ? -1 : 1));
    }
  }

  public int count() {
    return keys.length;
  }

  public long key(int i) {
    return keys[i];
  }

  public int neighbor(int i, int face) {
    if (face < 0 || face >= 6) throw new IllegalArgumentException();
    return neighbors[i * 6 + face];
  }
}
