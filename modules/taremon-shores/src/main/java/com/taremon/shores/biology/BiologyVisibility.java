package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.function.BiPredicate;

public final class BiologyVisibility {
  /** Loaded status is identical for every Y in a horizontal plane. Lifetime: one synchronous client tick. */
  public static final class Evaluation {
    private final int x, z;
    private final com.taremon.anchorlib.environment.AnchorGeometry geometry;
    private final BiPredicate<Integer, Integer> loaded;
    private final byte[] planes;
    private final it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap chunks =
        new it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap();

    public Evaluation(
        int x,
        int z,
        com.taremon.anchorlib.environment.AnchorGeometry geometry,
        BiPredicate<Integer, Integer> loaded) {
      this.x = x;
      this.z = z;
      this.geometry = geometry;
      this.loaded = loaded;
      planes = new byte[geometry.horizontalCount()];
    }

    private boolean chunk(int cx, int cz) {
      long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
      byte known = chunks.get(key);
      if (known == 0) {
        known = (byte) (loaded.test(cx, cz) ? 1 : -1);
        chunks.put(key, known);
      }
      return known > 0;
    }

    public boolean cell(int index) {
      if (index < 0 || index >= geometry.cellCount())
        throw new IllegalArgumentException("Outside geometry index");
      int plane = index % planes.length;
      byte known = planes[plane];
      if (known == 0)
        planes[plane] =
            known = (byte) (BiologyVisibility.cell(x, z, index, geometry, this::chunk) ? 1 : -1);
      return known > 0;
    }
  }

  public static boolean anchor(int x, int z, BiPredicate<Integer, Integer> loaded) {
    return anchor(x, z, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY, loaded);
  }

  public static boolean anchor(
      int x,
      int z,
      com.taremon.anchorlib.environment.AnchorGeometry g,
      BiPredicate<Integer, Integer> loaded) {
    for (int cx = Math.floorDiv(x + g.minBlock(), 16);
        cx <= Math.floorDiv(x + g.maxBlockExclusive(), 16);
        cx++)
      for (int cz = Math.floorDiv(z + g.minBlock(), 16);
          cz <= Math.floorDiv(z + g.maxBlockExclusive(), 16);
          cz++) if (loaded.test(cx, cz)) return true;
    return false;
  }

  public static boolean cell(int x, int z, int index, BiPredicate<Integer, Integer> loaded) {
    return cell(x, z, index, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY, loaded);
  }

  public static boolean cell(
      int x,
      int z,
      int index,
      com.taremon.anchorlib.environment.AnchorGeometry g,
      BiPredicate<Integer, Integer> loaded) {
    long k = g.keyAtIndex(index);
    int X = x + CellKey3D.x(k) * 3 - 1, Z = z + CellKey3D.z(k) * 3 - 1;
    for (int cx = Math.floorDiv(X, 16); cx <= Math.floorDiv(X + 2, 16); cx++)
      for (int cz = Math.floorDiv(Z, 16); cz <= Math.floorDiv(Z + 2, 16); cz++)
        if (!loaded.test(cx, cz)) return false;
    return true;
  }
}
