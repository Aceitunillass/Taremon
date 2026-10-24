package com.taremon.anchorlib.biology.genetics;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;

class PopulationStorage0797Test {
  static CompoundTag legacy(PopulationGenetics population) {
    var out = new CompoundTag();
    out.putInt("PopulationGeneticsVersion", 1);
    var state = population.save();
    out.putLong("Births", state.getLong("Births"));
    out.putDouble("DivisionMass", state.getDouble("DivisionMass"));
    var list = new ListTag();
    for (var cohort : population.inspectionCohorts()) {
      var row = new CompoundTag();
      row.put("Genome17", cohort.genome().save());
      row.putDouble("Fraction", cohort.fraction());
      list.add(row);
    }
    out.put("Cohorts", list);
    return out;
  }

  @Test void allLociAndAllelesRoundTrip() {
    var random = new Random(797);
    for (int i = 0; i < 1000; i++) {
      var g = Genome17.generate(random);
      byte[] bytes = new byte[23];
      g.writePacked(bytes, 3);
      assertEquals(g, Genome17.readPacked(bytes, 3));
      assertArrayEquals(g.values(), Genome17.readPacked(bytes, 3).values());
    }
  }

  @Test void fractionsAndCohortOrderRemainBitExact() {
    var p = new PopulationGenetics(797);
    for (int i = 0; i < 100; i++) p.mix(new PopulationGenetics(i), .017);
    var restored = new PopulationGenetics(797);
    restored.load(p.save());
    assertEquals(p.inspectionCohorts(), restored.inspectionCohorts());
    assertEquals(p.save(), restored.save());
    assertArrayEquals(p.variants(), restored.variants(), 0);
  }

  @Test void oldSavesMigrateWithoutDiscardingTheirGenetics() {
    var p = new PopulationGenetics(797);
    p.cohorts();
    for (int i = 0; i < 100; i++) p.grow(2.7, 20);
    var migrated = new PopulationGenetics(797);
    migrated.load(legacy(p));
    assertArrayEquals(p.variants(), migrated.variants(), 1e-12);
    assertEquals(2, migrated.save().getInt("PopulationGeneticsVersion"));
    var next = new PopulationGenetics(797);
    next.load(migrated.save());
    p.grow(1.3, 20); next.grow(1.3, 20);
    assertEquals(p.inspectionCohorts(), next.inspectionCohorts());
  }

  @Test void emptyPopulationsStayLazy() {
    var p = new PopulationGenetics(8);
    var saved = p.save();
    assertEquals(0, saved.getByteArray("CohortData").length);
    var q = new PopulationGenetics(8); q.load(saved);
    assertTrue(q.inspectionCohorts().isEmpty());
    assertEquals(p.cohorts(), q.cohorts());
  }

  @Test void invalidPackedTagsFailAtomically() {
    var p = new PopulationGenetics(7); p.cohorts();
    var expected = p.inspectionCohorts();
    for (int size : new int[]{1, 24, 26, 825}) {
      var tag = p.save(); tag.putByteArray("CohortData", new byte[size]);
      assertThrows(IllegalArgumentException.class, () -> p.load(tag));
      assertEquals(expected, p.inspectionCohorts());
    }
    var missing = p.save(); missing.remove("CohortData");
    assertThrows(IllegalArgumentException.class, () -> p.load(missing));
    var invalid = p.save(); var data = invalid.getByteArray("CohortData").clone();
    data[0] = (byte)255; invalid.putByteArray("CohortData", data);
    assertThrows(IllegalArgumentException.class, () -> p.load(invalid));
    assertEquals(expected, p.inspectionCohorts());
  }

  @Test void invalidWeightsAndFutureVersionsAreRejected() {
    var p = new PopulationGenetics(7); p.cohorts();
    for (double weight : new double[]{Double.NaN, Double.POSITIVE_INFINITY, 0, -1, 2}) {
      var t = p.save(); var data = t.getByteArray("CohortData").clone();
      java.nio.ByteBuffer.wrap(data).putDouble(Genome17.LOCUS_COUNT, weight);
      t.putByteArray("CohortData", data);
      assertThrows(IllegalArgumentException.class, () -> p.load(t));
    }
    var t = p.save(); t.putInt("PopulationGeneticsVersion", 3);
    assertThrows(IllegalArgumentException.class, () -> p.load(t));
  }
}
