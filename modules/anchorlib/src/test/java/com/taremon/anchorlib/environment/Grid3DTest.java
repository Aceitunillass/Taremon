package com.taremon.anchorlib.environment;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class Grid3DTest {
  private EnvironmentalGrid3D grid() {
    return new EnvironmentalGrid3D() {
      public GridScope scope() {
        return new GridScope("test:w", new UUID(0, 1));
      }

      public CellLayout3D layout() {
        return new CellLayout3D(3, 10, 20, -10);
      }

      public boolean containsCell(long k) {
        return Math.abs(CellKey3D.x(k)) < 3
            && Math.abs(CellKey3D.y(k)) < 3
            && Math.abs(CellKey3D.z(k)) < 3;
      }
    };
  }

  @Test
  void centralBoundsHaveRealBlockCenter() {
    var l = grid().layout();
    assertEquals(9, l.minX(0));
    assertEquals(19, l.minY(0));
    assertEquals(-11, l.minZ(0));
    for (int x = 9; x <= 11; x++)
      for (int y = 19; y <= 21; y++)
        for (int z = -11; z <= -9; z++) assertEquals(0, l.keyAt(x + .5, y + .5, z + .5));
  }

  @Test
  void neighboringCellsHaveNoGapsOrOverlap() {
    var l = grid().layout();
    for (int a = -2; a < 2; a++) {
      long k = CellKey3D.pack(a, a, a), n = CellKey3D.pack(a + 1, a + 1, a + 1);
      assertEquals(l.minX(k) + 3, l.minX(n));
      assertEquals(l.minY(k) + 3, l.minY(n));
      assertEquals(l.minZ(k) + 3, l.minZ(n));
    }
  }

  @Test
  void negativeBoundariesFloorRelativeToOrigin() {
    var l = new CellLayout3D(3, 0, 0, 0);
    assertEquals(-1, CellKey3D.x(l.keyAt(-1.001, 0, 0)));
    assertEquals(0, CellKey3D.x(l.keyAt(-1, 0, 0)));
    assertEquals(-1, CellKey3D.y(l.keyAt(0, -4, 0)));
    assertEquals(-2, CellKey3D.z(l.keyAt(0, 0, -4.001)));
  }

  @Test
  void signedPackedLimitsRoundTrip() {
    for (int x : new int[] {CellKey3D.MIN, -1, 0, 1, CellKey3D.MAX})
      for (int y : new int[] {CellKey3D.MIN, -1, 0, 1, CellKey3D.MAX})
        for (int z : new int[] {CellKey3D.MIN, -1, 0, 1, CellKey3D.MAX}) {
          long k = CellKey3D.pack(x, y, z);
          assertEquals(x, CellKey3D.x(k));
          assertEquals(y, CellKey3D.y(k));
          assertEquals(z, CellKey3D.z(k));
        }
    assertThrows(IllegalArgumentException.class, () -> CellKey3D.pack(CellKey3D.MAX + 1, 0, 0));
  }

  @Test
  void randomizedKeysCannotAliasAxes() {
    var random = new Random(1981);
    var keys = new HashSet<Long>();
    for (int i = 0; i < 10000; i++) {
      int x = random.nextInt(2000) - 1000,
          y = random.nextInt(2000) - 1000,
          z = random.nextInt(2000) - 1000;
      long k = CellKey3D.pack(x, y, z);
      assertEquals(x, CellKey3D.x(k));
      assertEquals(y, CellKey3D.y(k));
      assertEquals(z, CellKey3D.z(k));
      keys.add(k);
    }
    assertTrue(keys.size() > 9990);
  }

  @Test
  void sixNeighborsChangeExactlyOneAxis() {
    long k = CellKey3D.pack(-2, 3, -4);
    var seen = new HashSet<Long>();
    for (int axis = 0; axis < 3; axis++)
      for (int sign = -1; sign <= 1; sign += 2) {
        long n = CellKey3D.neighbor(k, axis, sign);
        assertEquals(
            1,
            Math.abs(CellKey3D.x(n) + 2)
                + Math.abs(CellKey3D.y(n) - 3)
                + Math.abs(CellKey3D.z(n) + 4));
        seen.add(n);
      }
    assertEquals(6, seen.size());
  }

  @Test
  void configurableOddSizesAndInvalidCoordinates() {
    assertEquals(5, new CellLayout3D(5, 0, 0, 0).size());
    assertThrows(IllegalArgumentException.class, () -> new CellLayout3D(2, 0, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> grid().layout().keyAt(Double.NaN, 0, 0));
  }

  @Test
  void visitingCountsRejectedCandidatesWithinBudget() {
    int[] hits = {0};
    assertEquals(9, grid().visitCells(-99, -99, -99, 99, 99, 99, 9, k -> hits[0]++));
    assertEquals(0, hits[0]);
    assertEquals(0, grid().visitCells(-2, -2, -2, 2, 2, 2, 0, k -> fail()));
    assertThrows(
        IllegalArgumentException.class, () -> grid().visitCells(0, 0, 0, 0, 0, 0, 65537, k -> {}));
  }

  @Test
  void sparseVolumeStoreIsLazyAndCapacityBounded() {
    var store = new SparseCellStore<String>(grid(), 2);
    for (int i = 0; i < 10000; i++) assertNull(store.get(0));
    assertEquals(0, store.size());
    assertSame(
        store.materialize(0, k -> "a"),
        store.materialize(
            0,
            k -> {
              fail();
              return "b";
            }));
    store.materialize(CellKey3D.pack(0, 1, 0), k -> "b");
    assertThrows(
        IllegalStateException.class, () -> store.materialize(CellKey3D.pack(0, 2, 0), k -> "c"));
    assertThrows(
        IllegalArgumentException.class, () -> store.materialize(CellKey3D.pack(0, 3, 0), k -> "c"));
  }

  @Test
  void sparseDirtyTombstonesAreScopedAndBounded() {
    var store = new SparseCellStore<String>(grid(), 1);
    store.materialize(0, k -> "a");
    store.remove(0);
    assertEquals(1, store.dirtyCount());
    assertThrows(
        IllegalStateException.class, () -> store.materialize(CellKey3D.pack(0, 1, 0), k -> "b"));
    store.drainDirty(1, k -> assertNull(store.get(k)));
    store.materialize(CellKey3D.pack(0, 1, 0), k -> "b");
    assertNull(new SparseCellStore<String>(grid(), 1).get(CellKey3D.pack(0, 1, 0)));
  }

  @Test
  void membershipMatchesThrowingReferenceAtWorldAndPackedBoundaries() {
    for (int origin : new int[] {0, -6000000, 6000000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
      var g =
          new MarineCellGrid(
              new GridScope("test:w", new UUID(1, 2)), origin, 97, -origin, AnchorGeometry.CUBE_75);
      double[] points = {
        Double.NaN,
        Double.NEGATIVE_INFINITY,
        Double.POSITIVE_INFINITY,
        Integer.MIN_VALUE,
        Integer.MAX_VALUE,
        -30000000,
        -6000000,
        -1.001,
        -1,
        0,
        1,
        6000000,
        30000000,
        origin - 37.,
        origin + 37.999,
        origin + 38.,
        origin
      };
      for (double x : points)
        for (double y : new double[] {97, Double.NaN, 30000000})
          for (double z : points) {
            boolean expected;
            try {
              expected = g.containsCell(g.layout().keyAt(x, y, z));
            } catch (IllegalArgumentException e) {
              expected = false;
            }
            assertEquals(expected, g.containsWorld(x, y, z));
          }
    }
  }
}
