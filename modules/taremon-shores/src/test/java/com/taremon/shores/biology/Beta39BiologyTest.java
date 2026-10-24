package com.taremon.shores.biology;

import com.taremon.anchorlib.environmentmodule.field.WaterBodyProfile;
import com.taremon.anchorlib.environmentmodule.sky.SolarClimate;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class Beta39BiologyTest {
  private CellResources cell() {
    var c = new CellResources(39);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.abiotic = 100;
    return c;
  }

  @Test
  void newWaterStartsOxygenatedButReloadNeverRefillsIt() {
    var c = cell();
    assertEquals(BiologyRates.get("initial_oxygen"), c.oxygen);
    c.oxygen = .001;
    for (int i = 0; i < 8; i++) c = CellResources.load(c.save());
    assertEquals(.001, c.oxygen);
    assertEquals(100, c.abiotic);
  }

  @Test
  void deepAtmosphericSourceCannotEraseExistingOxygen() {
    var c = cell();
    OxygenEcology.atmosphere(c, 5600, new WaterBodyProfile(24, 24, 1, 0), 0, .5);
    assertEquals(BiologyRates.get("initial_oxygen"), c.oxygen);
    c.oxygen = 0;
    OxygenEcology.atmosphere(c, 5600, new WaterBodyProfile(24, 24, 0, 0), 0, .5);
    assertEquals(0, c.oxygen);
  }

  @Test
  void exhaustedAnoxicPhytoCanWakeOnlyOnPaidLightAndMinerals() {
    var c = cell();
    c.phyto = 20;
    c.oxygen = 0;
    c.phytoBehavior.energy = 0;
    c.phytoBehavior.resting = true;
    double before = c.mass(), fixation = 0;
    for (int t = 0; t < 2000; t += 20) {
      c.advance(20, true, 0, .5, 1);
      fixation += c.phytoFlux.externalFixation;
    }
    assertTrue(c.phytoFlux.cost > 0);
    assertTrue(c.oxygen > 0);
    assertTrue(c.phytoBehavior.energy > 0);
    assertTrue(c.phytoBehavior.hunger < 1);
    assertEquals(before + fixation, c.mass(), 1e-8);
  }

  @Test
  void exhaustedAnoxicAlgaeCanRecoverWithoutFreeMatter() {
    var c = cell();
    c.oxygen = 0;
    var o = new SessileOrganism(UUID.randomUUID(), 1, 0, 39, SessileOrganism.Kind.MACROALGAE);
    o.energy = 0;
    double before = c.mass() + o.biomass, fixation = 0;
    for (int t = 0; t < 1000; t += 20) {
      o.advance(c, 20, 0, 1);
      fixation += o.producerFlux.externalFixation;
    }
    assertTrue(o.producerFlux.cost > 0);
    assertTrue(c.oxygen > 0);
    assertTrue(o.energy > 0);
    assertTrue(o.health > .5);
    assertEquals(before + fixation, c.mass() + o.biomass, 1e-8);
  }

  @Test
  void exhaustionCannotPhotosynthesizeInDarknessOrWithoutNutrients() {
    for (boolean dark : new boolean[] {false, true}) {
      var c = cell();
      c.phyto = 20;
      c.oxygen = 0;
      c.phytoBehavior.energy = 0;
      c.phytoBehavior.resting = true;
      var o = new SessileOrganism(UUID.randomUUID(), 1, 0, 39, SessileOrganism.Kind.MACROALGAE);
      o.energy = 0;
      if (!dark) c.abiotic = 0;
      c.advance(20, true, 0, .5, dark ? 0 : 1);
      o.advance(c, 20, 0, dark ? 0 : 1);
      assertEquals(0, c.phytoFlux.growth);
      assertEquals(0, o.producerFlux.growth);
      assertEquals(0, c.oxygen);
    }
  }

  @Test
  void partialHypoxiaIsContinuousAndGenomeToleranceStillApplies() {
    assertEquals(0, ModularFeeding.hypoxia(.06, 1));
    assertEquals(.4, ModularFeeding.hypoxia(.036, 1), 1e-12);
    assertEquals(1, ModularFeeding.hypoxia(0, 1));
    assertTrue(ModularFeeding.hypoxia(.02, 2) < ModularFeeding.hypoxia(.02, 1));
  }

  @Test
  void waterLightFallsContinuouslyAtEveryDepthWithoutSpecialCells() {
    double previous = 1;
    for (int depth = 1; depth <= 90; depth++) {
      double value = SolarClimate.effectiveLight(1, .5, depth, 1, true, .03);
      assertTrue(value < previous);
      assertEquals(Math.exp(-depth * (9.5 / 12) * .03), value, 1e-12);
      previous = value;
    }
    assertEquals(Math.exp(-9.5 * .03), SolarClimate.effectiveLight(1, .5, 12, 1, true, .03), 1e-12);
    assertEquals(
        .2 * Math.exp(-9.5 * .03), SolarClimate.effectiveLight(.8, .5, 12, .25, true, .03), 1e-12);
    assertEquals(0, SolarClimate.effectiveLight(0, 0, 12, 1, true, .03));
  }

  @Test
  void populationInspectorProgressUsesActualMassScaleWithoutChangingStocks() {
    var c = cell();
    c.phyto = 20;
    var saved = c.save();
    var row = BiomassInspection.aggregateSummary(UUID.randomUUID(), 0, c, false);
    assertEquals(.5, row.get("progress").getAsDouble());
    for (String s : new String[] {"hunger", "energy", "happiness", "oxygen", "progress"})
      assertTrue(row.get(s).getAsDouble() >= 0 && row.get(s).getAsDouble() <= 1);
    assertEquals(saved, c.save());
  }
}
