package com.taremon.anchorlib.environment;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InvalidCellKeyTest {
  @Test void outsideSentinelsNeverAliasRealSignedCoordinateCells() {
    for (var geometry : new AnchorGeometry[]{AnchorGeometry.LEGACY, AnchorGeometry.CUBE_75, AnchorGeometry.CUBE_93}) {
      var grid = new MarineCellGrid(new GridScope("qa", new UUID(0, 1)), 0, 80, 0, geometry);
      assertThrows(IllegalArgumentException.class, () -> grid.cellAt(1000, 80, 0));
      for (long key : new long[]{-1L, Long.MIN_VALUE, Long.MIN_VALUE | CellKey3D.pack(1, 0, 0)}) {
        assertEquals(-1, geometry.index(key), "Invalid high bit: " + geometry + " / " + key);
        assertFalse(grid.containsCell(key));
      }
      assertTrue(grid.containsCell(CellKey3D.pack(-1, -1, -1)), "Negative coordinates are legitimate");
    }
  }
  @Test void everySupportedGeometryPreservesAllValidKeysAndIndices() {
    for (var shape : AnchorShape.values()) {
      for (int extent = 0; extent <= 15; extent++) {
        if (shape == AnchorShape.LEGACY_CYLINDER && extent != 10) continue;
        var geometry = new AnchorGeometry(shape, 3, extent);
        for (int i = 0; i < geometry.cellCount(); i++) {
          long key = geometry.keyAtIndex(i);
          assertTrue(key >= 0);
          assertEquals(i, geometry.index(key));
          assertEquals(-1, geometry.index(key | Long.MIN_VALUE));
        }
      }
    }
  }
}
