package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;

class Physiology012Test {
  @Test
  void initialReserveIsFiniteAndVolumeProportional() {
    var c = new CellResources(1);
    c.initializeWater(9);
    assertEquals(40. / 3, c.abiotic);
    assertEquals(8. / 3, c.detritus);
    assertEquals(.85, c.oxygen);
    c.abiotic = 0;
    c.detritus = 0;
    c.oxygen = .1;
    c.initializeWater(27);
    assertEquals(0, c.abiotic);
    assertEquals(.1, c.oxygen);
  }

  @Test
  void resurveyOfKnownWaterCannotMintInitialMass() {
    var c = new CellResources(1);
    c.initializeWater(27, false);
    assertEquals(0, c.mass());
    c.initializeWater(27, true);
    assertEquals(0, c.mass());
  }

  @Test
  void oldWorldDepletionRemainsDepleted() {
    var tag = new CompoundTag();
    tag.putInt("ResourceVersion", 2);
    tag.putDouble("Oxygen", 0);
    var c = CellResources.load(tag);
    c.initializeWater(27);
    assertEquals(0, c.mass());
    assertEquals(0, c.oxygen);
  }

  @Test
  void newUnobservedCellStillInitializesAfterReload() {
    var c = CellResources.load(new CellResources(1).save());
    c.initializeWater(27);
    assertEquals(48, c.mass());
  }

  @Test
  void refillTopsUpWithoutStackingOrCloningLife() {
    var c = new CellResources(1);
    c.aquatic = true;
    c.phyto = 3;
    c.zoo = 2;
    c.initializeWater(27);
    c.initializeAir(4);
    c.oxygen = .1;
    c.abiotic = 1;
    c.airOxygen = .1;
    c.refillInitial();
    assertEquals(40, c.abiotic);
    assertEquals(.85, c.oxygen);
    assertEquals(.99, c.airOxygen);
    var t = c.save();
    c.refillInitial();
    assertEquals(t, c.save());
    assertEquals(3, c.phyto);
    assertEquals(2, c.zoo);
    c.abiotic = 90;
    c.refillInitial();
    assertEquals(90, c.abiotic);
  }

  @Test
  void airAndWaterStocksCannotBeConfused() {
    var c = new CellResources(1);
    c.initializeAir(1);
    c.oxygen = .3;
    var air = new AtmosphericOxygen.Sample(c, false);
    assertEquals(99, air.take(200));
    assertEquals(0, c.airOxygen);
    assertEquals(.3, c.oxygen);
    assertEquals(0, air.take(1));
  }

  @Test
  void oxidationCannotSpendMissingAirOrReserve() {
    var c = new CellResources(1);
    c.initializeAir(1);
    c.airOxygen = .000001;
    var m = new AnimalMetabolism();
    m.reserve = .1;
    double initial = m.reserve + c.abiotic;
    double paid =
        AtmosphericOxygen.oxidize(new AtmosphericOxygen.Sample(c, false), c, m, 100, 10000);
    assertTrue(paid > 0 && paid < .1);
    assertEquals(initial, m.reserve + c.abiotic, 1e-14);
    assertEquals(0, c.airOxygen, 1e-14);
  }

  @Test
  void airInventoryPersistsWithoutRefillingOnSurvey() {
    var c = new CellResources(1);
    c.initializeAir(27);
    c.airOxygen = .2;
    var copy = CellResources.load(c.save());
    copy.initializeAir(27);
    assertEquals(.2, copy.airOxygen);
    assertEquals(c.save(), copy.save());
  }

  @Test
  void deficitIsContinuousAndExposureTracksSeveritySquared() {
    var p = AnimalPhysiology.HAGFISH;
    assertEquals(0, AnimalPhysiology.deficit(p, .05, 1));
    assertEquals(.5, AnimalPhysiology.deficit(p, .025, 1));
    assertEquals(1, AnimalPhysiology.deficit(p, 0, 1));
    assertEquals(25, AnimalPhysiology.exposure(0, 100, .5));
    assertEquals(0, AnimalPhysiology.exposure(25, 20, 0));
  }

  @Test
  void restingAndStarvationConserveRatherThanCreateReserves() {
    var c = new CellResources(1);
    c.aquatic = true;
    c.oxygen = 1;
    var m = new AnimalMetabolism();
    double before = m.reserve + c.abiotic;
    double rate = AnimalPhysiology.maintenance(AnimalPhysiology.BIVALVE, 1, true, 0);
    m.respire(c, 4, 21 * 5600 * rate);
    assertTrue(m.reserve > 0);
    assertEquals(before, m.reserve + c.abiotic, 1e-12);
    assertFalse(AnimalPhysiology.depleted(m.reserve));
  }

  @Test
  void distinctGroupsHaveDistinctToleranceWithoutImmunity() {
    assertTrue(
        AnimalPhysiology.HAGFISH.anoxiaGraceDays() > AnimalPhysiology.FISH.anoxiaGraceDays());
    for (var p :
        new AnimalPhysiology.Profile[] {
          AnimalPhysiology.BIVALVE,
          AnimalPhysiology.GASTROPOD,
          AnimalPhysiology.JELLY,
          AnimalPhysiology.WHALE,
          AnimalPhysiology.GULL
        }) {
      assertTrue(p.basal() > 0);
      assertTrue(p.hungerPerDay() > 0);
      assertTrue(p.anoxiaGraceDays() > 0);
      assertTrue(
          AnimalPhysiology.maintenance(p, .3, true, 0)
              < AnimalPhysiology.maintenance(p, .3, false, 0));
    }
  }

  @Test
  void everyMorphResolvesToAProfile() {
    for (var m : com.taremon.shores.fauna.FaunaMorph.values()) {
      assertNotNull(AnimalPhysiology.of(m.name()));
      if (m.zooid()) assertSame(AnimalPhysiology.JELLY, AnimalPhysiology.of(m.name()));
    }
    for (var m : com.taremon.shores.ecology.ShoreMorph.values())
      assertNotNull(AnimalPhysiology.of(m.name()));
  }

  @Test
  void darknessPaysRespirationAndCannotPhotosynthesize() {
    var c = new CellResources(1);
    c.aquatic = true;
    c.oxygenKnown = true;
    c.phyto = 20;
    c.zoo = 8;
    c.abiotic = 40;
    c.detritus = 8;
    double mass = c.mass(), oxygen = c.oxygen;
    c.advance(560, true, 1, .5, 0);
    assertEquals(0, c.phytoFlux.growth);
    assertTrue(c.oxygen < oxygen);
    assertEquals(mass, c.mass(), 1e-10);
  }

  @Test
  void fullLightPaysNutrientsAndClosedMassRemainsConserved() {
    var c = new CellResources(1);
    c.aquatic = true;
    c.phyto = 20;
    c.zoo = 8;
    c.abiotic = 40;
    c.detritus = 8;
    double mass = c.mass();
    c.advance(200, true, 0, .5, 1);
    assertTrue(c.phytoFlux.growth > 0);
    assertEquals(0, c.phytoFlux.externalFixation);
    assertEquals(mass, c.mass(), 1e-9);
  }
}
