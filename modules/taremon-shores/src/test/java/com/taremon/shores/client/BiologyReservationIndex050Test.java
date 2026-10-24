package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class BiologyReservationIndex050Test {
  @Test
  void indexedQueriesKeepExactBoundsAndOriginalOrder() {
    var bounds = new ArrayList<BiologyLayout.Bounds>();
    var random = new Random(50);
    for (int i = 0; i < 1000; i++) {
      double x = random.nextInt(60) - 30, y = random.nextInt(30) - 15, z = random.nextInt(60) - 30;
      bounds.add(
          new BiologyLayout.Bounds(
              x,
              y,
              z,
              x + random.nextDouble() * 6 + .01,
              y + random.nextDouble() * 6 + .01,
              z + random.nextDouble() * 6 + .01));
    }
    var index = new BiologyReservationIndex(bounds);
    for (int i = 0; i < 200; i++) {
      var c =
          Beta3245Fixtures.cell(
              com.taremon.anchorlib.environment.AnchorGeometry.CUBE_75, i % 24, 0);
      long key = c.geometry().keyAtIndex(c.index());
      double x = com.taremon.anchorlib.environment.CellKey3D.x(key) * 3,
          y = com.taremon.anchorlib.environment.CellKey3D.y(key) * 3,
          z = com.taremon.anchorlib.environment.CellKey3D.z(key) * 3;
      var box = new BiologyLayout.Bounds(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2);
      assertEquals(
          bounds.stream().filter(box::intersects).toList(),
          index.at(c).stream().filter(box::intersects).toList());
    }
  }
}
