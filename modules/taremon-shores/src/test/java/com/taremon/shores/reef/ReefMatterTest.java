package com.taremon.shores.reef;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

class ReefMatterTest {
  CellResources wet() {
    var c = new CellResources(42);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.abiotic = 10;
    return c;
  }

  @Test
  void spongePrefersDetritusAndDoesNotEatPhytoplankton() {
    var c = wet();
    c.detritus = 1;
    c.phyto = 2;
    var m = new AnimalMetabolism();
    m.reserve = 0;
    double before = c.mass() + m.reserve;
    var food = SpongeReefDiet.consume(c, m, .1, true, 1);
    assertEquals(.1, food.detritus(), 1e-12);
    assertEquals(0, food.abiotic());
    assertEquals(.065, m.reserve, 1e-12);
    assertEquals(2, c.phyto);
    assertEquals(before, c.mass() + m.reserve, 1e-12);
    assertTrue(c.abiotic > 10);
  }

  @Test
  void mineralFallbackIsLessEfficientPaidAndCannotBorrowItsOwnNewWaste() {
    var c = wet();
    c.abiotic = 0;
    c.detritus = .05;
    var m = new AnimalMetabolism();
    m.reserve = 0;
    var meal = SpongeReefDiet.consume(c, m, .1, true, 1);
    assertEquals(0, meal.abiotic());
    assertEquals(.05, meal.detritus());
    var mineral = wet();
    var n = new AnimalMetabolism();
    n.reserve = 0;
    var alt = SpongeReefDiet.consume(mineral, n, .1, false, 1);
    assertEquals(.1, alt.abiotic(), 1e-12);
    assertEquals(.008, n.reserve, 1e-12);
    assertTrue(alt.hungerRelief() < meal.hungerRelief());
    assertTrue(alt.oxygen() > 0);
  }

  @Test
  void mineralSaltHasAnExactlyDebitedOriginAndNoOxygenMeansNoConversion() {
    var c = wet();
    c.hydrology.initialized = true;
    c.hydrology.referenceVolume = c.hydrology.volume = 27;
    var m = new AnimalMetabolism();
    m.reserve = 0;
    double before = c.mass();
    var meal = SpongeReefDiet.consume(c, m, .1, true, 1);
    assertTrue(meal.salt() > 0);
    assertEquals(before, c.mass() + m.reserve + c.hydrology.pendingBiogenicSalt, 1e-12);
    c.oxygen = 0;
    assertEquals(0, SpongeReefDiet.consume(c, m, .1, true, 1).mass());
  }

  @Test
  void repeatedMineralDigestionNeverCreatesTotalMatterOrOverfillsReserve() {
    var c = wet();
    c.hydrology.initialized = true;
    c.hydrology.referenceVolume = c.hydrology.volume = 27;
    var m = new AnimalMetabolism();
    m.reserve = 3.99;
    double before = c.mass() + m.reserve;
    for (int i = 0; i < 500; i++) {
      SpongeReefDiet.consume(c, m, .02, true, 1);
      assertEquals(before, c.mass() + m.reserve + c.hydrology.pendingBiogenicSalt, 1e-9);
      assertTrue(m.reserve <= 4 && c.abiotic >= 0 && c.oxygen >= 0);
    }
  }

  @Test
  void darknessHasZeroPhotosynthesisAndContinuousRespiration() {
    var c = wet();
    var s = new ReefSymbiosis();
    double before = c.mass() + s.mass, oxygen = c.oxygen;
    s.advance(c, 0, .5, 1, 100);
    assertEquals(0, s.flux.growth);
    assertTrue(c.oxygen < oxygen && s.flux.respiration > 0);
    assertEquals(before, c.mass() + s.mass, 1e-12);
  }

  @Test
  void lightAndNutrientsPayRealProductionThenHostTransferCanOnlyHappenOnce() {
    var c = wet();
    var s = new ReefSymbiosis();
    var host = new AnimalMetabolism();
    host.reserve = 0;
    double before = c.mass() + s.mass;
    var dark = new ReefSymbiosis();
    dark.advance(wet(), 0, .5, 1, 20);
    s.advance(c, 1, .5, 1, 20);
    assertTrue(s.flux.growth > dark.flux.growth);
    double granted = s.transfer(host);
    assertTrue(granted > 0);
    assertEquals(0, s.transfer(host));
    assertEquals(before, c.mass() + s.mass + host.reserve, 1e-12);
  }

  @Test
  void restingStopsPhotosynthesisWithoutInventingExtraRespiration() {
    var one = wet();
    var two = wet();
    var a = new ReefSymbiosis();
    var b = new ReefSymbiosis();
    a.advance(one, 0, .5, 1, 20);
    b.advance(two, 1, .5, 0, 20);
    assertEquals(0, b.flux.growth);
    assertEquals(a.flux.respiration, b.flux.respiration, 1e-12);
  }

  @Test
  void stressBleachesContinuouslyAndViablePopulationCanRecover() {
    var c = wet();
    var s = new ReefSymbiosis();
    double previous = s.pigment;
    for (int i = 0; i < 100; i++) {
      s.advance(c, .8, 1, 1, 20);
      assertTrue(s.pigment <= previous + 1e-12);
      assertTrue(previous - s.pigment < .03);
      previous = s.pigment;
    }
    double pale = s.pigment;
    for (int i = 0; i < 400; i++) s.advance(c, .8, 28. / 42, 1, 20);
    assertTrue(s.pigment > pale);
    assertTrue(s.mass > 0);
    var t = new CompoundTag();
    s.save(t);
    var copy = new ReefSymbiosis();
    copy.load(t);
    assertEquals(s.pigment, copy.pigment);
    assertEquals(s.mass, copy.mass);
  }

  @Test
  void zeroNutrientsCannotFundPhotosynthesisAndFullHostCannotLosePopulationMass() {
    var c = wet();
    c.abiotic = 0;
    var s = new ReefSymbiosis();
    s.advance(c, 1, .5, 1, 20);
    assertEquals(0, s.flux.growth);
    var m = new AnimalMetabolism();
    m.reserve = 4;
    double before = s.mass;
    assertEquals(0, s.transfer(m));
    assertEquals(before, s.mass);
  }

  @Test
  void growthKeepsConnectedDeterministicPersistedNativeCoralTopology() {
    var g = new ReefGrowth();
    for (int i = 0; i < 80; i++) {
      var choices = g.candidates(42);
      assertFalse(choices.isEmpty());
      var n = choices.getFirst();
      assertTrue(g.touches(n));
      g.units.add(n);
    }
    var t = new CompoundTag();
    g.save(t);
    var copy = new ReefGrowth();
    copy.load(t);
    assertEquals(g.units, copy.units);
    assertEquals(g.candidates(42), copy.candidates(42));
  }

  @Test
  void hostAndSymbiontHaveDifferentRealGuilds() {
    ShoreGuilds.bootstrap();
    assertEquals(ShoreGuilds.PHYTOPLANKTON, ReefSymbiontMorph.REEF_SYMBIONT.guild());
    assertEquals(
        ShoreGuilds.ECHINODERM, com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM.guild());
    assertNotSame(
        ReefSymbiontMorph.REEF_SYMBIONT.guild(),
        com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM.guild());
  }
}
