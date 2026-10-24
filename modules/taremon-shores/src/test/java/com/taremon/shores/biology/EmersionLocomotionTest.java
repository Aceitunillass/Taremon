package com.taremon.shores.biology;

import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.fauna.FaunaMorph;
import com.taremon.anchorlib.environmentmodule.field.ThermalModel;
import com.taremon.shores.client.GullPose;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmersionLocomotionTest {
  @Test
  void warmthRisesAndColdSinksForBothFluids() {
    for (double cap : new double[] {.04, .08}) {
      assertTrue(ThermalModel.convection(.8, .5, cap) > 0);
      assertTrue(ThermalModel.convection(.2, .5, cap) < 0);
      assertEquals(0, ThermalModel.convection(.5, .5, cap));
      assertEquals(cap, ThermalModel.convection(1, 0, cap));
      assertEquals(-cap, ThermalModel.convection(0, 1, cap));
    }
  }

  @Test
  void requestedLandSpeedAndCostsAreSeparateFromSwimming() {
    assertEquals(.5, EmersionLocomotion.speed(ShoreMorph.SEA_SLUG, false));
    assertEquals(5, EmersionLocomotion.cost(ShoreMorph.SEA_SLUG, false));
    assertEquals(1, EmersionLocomotion.speed(ShoreMorph.SEA_SLUG, true));
    assertEquals(1, EmersionLocomotion.cost(ShoreMorph.SEA_SLUG, true));
    for (var m : new FaunaMorph[] {FaunaMorph.SEA_STAR, FaunaMorph.SEA_CUCUMBER}) {
      assertEquals(2, EmersionLocomotion.cost(m, false));
      assertEquals(1, EmersionLocomotion.cost(m, true));
    }
  }

  @Test
  void drinkingIsAnObservableMotionDistinctFromSleep() {
    assertNotEquals(GullPose.at("DRINK", 8, false, false), GullPose.at("DRINK", 32, false, false));
    assertNotEquals(GullPose.at("DRINK", 8, false, false), GullPose.at("REST", 8, false, false));
    assertEquals(0, GullPose.at("DRINK", 8, false, false).get("left_leg").x());
  }

  @Test
  void emersionWorkReturnsEveryBurnedUnitToExistingMinerals() {
    var c = new CellResources(1);
    var m = new AnimalMetabolism();
    m.reserve = 1;
    double total = m.reserve + c.abiotic + c.detritus;
    double normal = m.expendInAir(c, 1, 20);
    double extra = m.expendInAir(c, 1, 80);
    assertEquals(4 * normal, extra, 1e-12);
    assertEquals(total, m.reserve + c.abiotic + c.detritus, 1e-12);
    double oxygen = c.oxygen;
    m.expendInAir(c, 1, 1e10);
    assertEquals(0, m.reserve);
    assertEquals(oxygen, c.oxygen);
    assertEquals(total, m.reserve + c.abiotic + c.detritus, 1e-12);
  }
}
