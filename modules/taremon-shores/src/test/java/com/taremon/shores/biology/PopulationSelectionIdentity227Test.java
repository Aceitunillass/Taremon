package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;

class PopulationSelectionIdentity227Test {
  @Test
  void directPopulationIdentityMatchesDisplayedAndSavedIdentifiersWithoutChangingBiomass() {
    var random = new Random(227);
    var cell = new CellResources(39);
    for (int i = 0; i < 256; i++) {
      var anchor = new UUID(random.nextLong(), random.nextLong());
      long key = random.nextLong();
      cell.phyto = i % 2 == 0 ? 0 : random.nextDouble() * 100;
      cell.zoo = i % 3 == 0 ? 0 : random.nextDouble() * 100;
      var saved = cell.save();
      for (boolean zoo : new boolean[] {false, true}) {
        var expected =
            UUID.nameUUIDFromBytes(
                (anchor + ":" + key + ":" + zoo).getBytes(StandardCharsets.UTF_8));
        var direct = BiomassInspection.aggregateId(anchor, key, zoo);
        var displayed =
            BiomassInspection.aggregateSummary(anchor, key, cell, zoo).get("uuid").getAsString();
        assertEquals(expected, direct);
        assertEquals(displayed, direct.toString());
        assertSame(direct, BiomassInspection.aggregateId(anchor, key, zoo));
      }
      assertEquals(saved, cell.save());
    }
  }
}
