package com.taremon.shores.fauna;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FaunaDietPhysicsTest {
  private BiologyStore store() {
    var s = new BiologyStore(java.util.UUID.randomUUID());
    var c = s.cell(0);
    c.known = c.aquatic = true;
    c.phyto = c.zoo = c.detritus = 10;
    return s;
  }

  @Test
  void exactAuthorizedDiet() {
    assertEquals(.8, LocalFeeding.preference(FaunaMorph.SEAHORSE, LocalFeeding.Food.ZOOPLANKTON));
    assertNull(LocalFeeding.plan(FaunaMorph.SEAHORSE, LocalFeeding.Food.PHYTOPLANKTON));
    assertEquals(.7, LocalFeeding.preference(FaunaMorph.SEA_CUCUMBER, LocalFeeding.Food.DETRITUS));
    assertEquals(
        .2, LocalFeeding.preference(FaunaMorph.SEA_CUCUMBER, LocalFeeding.Food.PHYTOPLANKTON));
    assertEquals(
        .1, LocalFeeding.preference(FaunaMorph.SEA_CUCUMBER, LocalFeeding.Food.ZOOPLANKTON));
    for (var f : LocalFeeding.Food.values()) assertNull(LocalFeeding.plan(FaunaMorph.SEA_STAR, f));
  }

  @Test
  void weightedMealConservesActualPaidMatter() {
    var s = store();
    var c = s.cell(0);
    double before = c.mass();
    var meal = LocalFeeding.consume(s, 0, FaunaMorph.SEA_CUCUMBER, 1);
    assertEquals(1, meal.mass(), 1e-12);
    assertEquals(9.3, c.detritus, 1e-12);
    assertEquals(9.8, c.phyto, 1e-12);
    assertEquals(9.9, c.zoo, 1e-12);
    assertEquals(.555, meal.assimilable(), 1e-12);
    assertEquals(.65, meal.nutrition(), 1e-12);
    assertEquals(before, c.mass() + meal.mass(), 1e-12);
  }

  @Test
  void shortagesRedistributeAmongAuthorizedFoods() {
    var s = store();
    var c = s.cell(0);
    c.detritus = c.phyto = 0;
    c.zoo = .3;
    var meal = LocalFeeding.consume(s, 0, FaunaMorph.SEA_CUCUMBER, 1);
    assertEquals(.3, meal.mass(), 1e-12);
    assertEquals(0, c.zoo);
    assertEquals(.24, meal.assimilable(), 1e-12);
  }

  @Test
  void fullReserveReturnsEverythingOnce() {
    var s = store();
    var c = s.cell(0);
    var m = new AnimalMetabolism();
    m.reserve = 4;
    double before = c.mass() + m.reserve;
    var meal = LocalFeeding.consume(s, 0, FaunaMorph.SEAHORSE, .4);
    m.ingest(c, meal.mass(), meal.assimilable() / meal.mass());
    assertEquals(4, m.reserve);
    assertEquals(before, c.mass() + m.reserve, 1e-12);
    assertEquals(.04, c.abiotic, 1e-12);
  }

  @Test
  void preyOnlyStarNeverValuesPlankton() {
    assertEquals(0, LocalFeeding.foodValue(FaunaMorph.SEA_STAR, 100, 100, 100, 100, 0));
    assertTrue(LocalFeeding.foodValue(FaunaMorph.SEA_STAR, 0, 0, 0, 0, 1) > 0);
  }

  @Test
  void buoyancyEffortIsCapabilitySpecific() {
    assertEquals(1, AquaticEffort.multiplier(CnidarianMorph.JELLYFISH, false));
    for (var m :
        new com.taremon.anchorlib.identity.Morph[] {
          ShoreMorph.SEA_SLUG, ShoreMorph.CHONKY_SHRIMP, FaunaMorph.SEAHORSE
        }) assertEquals(2, AquaticEffort.multiplier(m, false));
    for (var m :
        new com.taremon.anchorlib.identity.Morph[] {
          ShoreMorph.CLAM, ShoreMorph.TURBAN_SNAIL, FaunaMorph.SHORE_CRAB
        }) assertEquals(6, AquaticEffort.multiplier(m, false));
    assertEquals(3, AquaticEffort.multiplier(CnidarianMorph.ANEMONE, false));
    assertFalse(AquaticEffort.driftStop(.62, .669));
    assertTrue(AquaticEffort.driftStop(.62, .67));
  }

  @Test
  void reproductiveSexRemainsPersisted() {
    var h = new AnimalLifeHistory(false, 1);
    h.sex(AnimalLifeHistory.Sex.HERMAPHRODITE);
    var tag = new net.minecraft.nbt.CompoundTag();
    h.save(tag);
    var copy = new AnimalLifeHistory(false, 0);
    copy.load(tag);
    assertEquals(AnimalLifeHistory.Sex.HERMAPHRODITE, copy.sex());
  }
}
