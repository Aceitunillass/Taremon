package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BiomassIdCache0796Test {
  @Test
  void identitiesRemainBitForBitCompatibleWithExistingWorldSaves() {
    for (UUID anchor : new UUID[] {new UUID(0, 0), new UUID(1, 2), UUID.fromString("a2f8d025-57d6-44c1-80c0-655223960f3f")}) {
      for (long cell : new long[] {0, -1, 1, 1234, 0x7fffffffL, Long.MIN_VALUE, Long.MAX_VALUE}) {
        for (boolean zoo : new boolean[] {false, true}) {
          UUID expected = UUID.nameUUIDFromBytes(
              (anchor + ":" + cell + ":" + zoo).getBytes(StandardCharsets.UTF_8));
          UUID first = BiomassInspection.aggregateId(anchor, cell, zoo);
          assertEquals(expected, first);
          assertSame(first, BiomassInspection.aggregateId(anchor, cell, zoo));
        }
      }
    }
  }
}
