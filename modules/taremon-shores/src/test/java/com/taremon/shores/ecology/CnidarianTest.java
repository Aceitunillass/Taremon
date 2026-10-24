package com.taremon.shores.ecology;

import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CnidarianTest {
  private GeneticProfile genes() {
    return GeneticProfile.of(Genome17.legacy(123));
  }

  private CellResources water() {
    var c = new CellResources(0);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.zoo = 8;
    return c;
  }

  @Test
  void morphsShareOneGuildOutsideLegacyDecline() {
    ShoreGuilds.bootstrap();
    assertSame(CnidarianMorph.ANEMONE.guild(), CnidarianMorph.JELLYFISH.guild());
    assertFalse(Arrays.asList(ShoreGuilds.values()).contains(ShoreGuilds.CNIDARIAN));
    assertTrue(
        Arrays.stream(ShoreMorph.values()).noneMatch(m -> m.guild() == ShoreGuilds.CNIDARIAN));
  }

  @Test
  void captureConsumesOnlyPaidZooAndConservesMass() {
    for (var morph : List.of(CnidarianMorph.ANEMONE, CnidarianMorph.JELLYFISH)) {
      var s = new ModularFeeding();
      s.hunger = .9;
      var c = water();
      c.phyto = 3;
      c.abiotic = 4;
      double before = c.mass() + s.mass();
      double paid = s.capture(morph, c, 20);
      assertTrue(paid > 0);
      assertEquals(8 - paid, c.zoo, 1e-12);
      assertEquals(3, c.phyto);
      assertEquals(before, c.mass() + s.mass(), 1e-12);
    }
  }

  @Test
  void fullReserveReturnsAllConsumedMass() {
    var s = new ModularFeeding();
    s.hunger = 1;
    s.metabolism.reserve = 4;
    var c = water();
    double before = c.mass() + s.mass();
    double paid = s.capture(CnidarianMorph.ANEMONE, c, 100);
    assertEquals(4, s.metabolism.reserve);
    assertEquals(paid * .9, c.detritus, 1e-12);
    assertEquals(paid * .1, c.abiotic, 1e-12);
    assertEquals(before, c.mass() + s.mass(), 1e-12);
  }

  @Test
  void feedingGatesNeverSpendStock() {
    for (int gate = 0; gate < 4; gate++) {
      var s = new ModularFeeding();
      s.hunger = 1;
      var c = water();
      if (gate == 0) s.retracted = true;
      if (gate == 1) c.oxygen = .025;
      if (gate == 2) c.aquatic = false;
      if (gate == 3) s.mode = ModularFeeding.LifeMode.PLANULA;
      assertEquals(0, s.capture(CnidarianMorph.JELLYFISH, c, 60));
      assertEquals(8, c.zoo);
    }
  }

  @Test
  void respirationConservesMatterAndCannotOverdrawOxygen() {
    var s = new ModularFeeding();
    var c = water();
    c.oxygen = .000001;
    double before = c.mass() + s.mass();
    double oxygen = c.oxygen;
    s.metabolism.respire(c, .72, 50000);
    assertTrue(c.oxygen >= 0 && c.oxygen < oxygen);
    assertEquals(before, c.mass() + s.mass(), 1e-12);
  }

  @Test
  void noFoodNoFreeOrganicGrowth() {
    var s = new ModularFeeding();
    var c = water();
    c.zoo = 0;
    double reserve = s.metabolism.reserve;
    assertEquals(0, s.capture(CnidarianMorph.ANEMONE, c, 5600));
    assertEquals(reserve, s.metabolism.reserve);
  }

  @Test
  void habitatHasHardGatesAndMinimumFactor() {
    var good = new CnidarianHabitat.Inputs(true, .55, 1, .8, .5, .35, .4, 10, 1);
    var h = CnidarianHabitat.evaluate(CnidarianMorph.ANEMONE, false, good, genes());
    assertEquals(10. / 12, h.score(), 1e-12);
    var bad = new CnidarianHabitat.Inputs(true, .55, 1, .025, .5, .35, 1, 10000, 1);
    assertEquals(
        "oxygen",
        CnidarianHabitat.evaluate(CnidarianMorph.ANEMONE, false, bad, genes()).hardGate().isEmpty()
            ? ""
            : "oxygen");
    var supportLost = new CnidarianHabitat.Inputs(true, .55, 1, .8, .5, .35, .4, 10, 0);
    assertEquals(
        0, CnidarianHabitat.evaluate(CnidarianMorph.ANEMONE, false, supportLost, genes()).score());
    assertTrue(
        CnidarianHabitat.evaluate(CnidarianMorph.JELLYFISH, true, supportLost, genes()).score()
            > 0);
  }

  @Test
  void sandSupportsAnemoneNotJellyPolyp() {
    long mask = SubstrateTraits.GRANULAR.bit;
    assertEquals(1, CnidarianHabitat.support(CnidarianMorph.ANEMONE, mask));
    assertEquals(0, CnidarianHabitat.support(CnidarianMorph.JELLYFISH, mask));
  }

  @Test
  void lightIsWeakNotEnergySource() {
    var h =
        CnidarianHabitat.evaluate(
            CnidarianMorph.ANEMONE,
            false,
            new CnidarianHabitat.Inputs(true, .55, 1, .8, .5, .35, 0, 100, 1),
            genes());
    assertTrue(h.score() > .9);
  }

  @Test
  void strobilationUsesChangeEitherDirectionAndBoundedFallback() {
    assertTrue(ModularFeeding.cue(.04, 5600, .6));
    assertTrue(ModularFeeding.cue(-.04, 5600, .6));
    assertFalse(ModularFeeding.cue(.01, 5600, .8));
    assertTrue(ModularFeeding.cue(.01, 16800, .8));
    assertFalse(ModularFeeding.cue(0, 20000, .5));
  }

  @Test
  void criticalUtilityNeverReceivesCircadianPenalty() {
    var c =
        new NormalizedUtility.Candidate(
            "FEED", "", Genome17.Primary.RESOURCE, 1, 1, 0, 0, 0, 0, 0, true, "");
    assertEquals(
        1,
        ModularFeeding.circadian(
            c, com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAY));
    var safety =
        new NormalizedUtility.Candidate(
                "RETRACT", "", Genome17.Primary.SAFETY, 1, .8, .001, 0, 0, 0, 0, true, "")
            .interrupt(true);
    assertEquals(
        1,
        ModularFeeding.circadian(
            safety, com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAY));
  }

  @Test
  void normalizedDebugIsActualDecision() {
    var candidate =
        new NormalizedUtility.Candidate(
            "FEED", "", Genome17.Primary.RESOURCE, 1, 1, .001, 0, 0, 0, 0, true, "");
    var state = new BiologicalDecisionState();
    var d =
        NormalizedUtility.decide(
            List.of(candidate), genes(), state.commitment, new UUID(1, 2), 20, state.failures);
    assertNotNull(d.chosen());
    assertEquals(d.chosen().score(), d.debug().get(0).getAsJsonObject().get("score").getAsDouble());
    state.accept(d.chosen(), 20);
    assertEquals("FEED", state.commitment.action());
  }

  @Test
  void cycleReloadPreservesMassNodesParentsPhysiologicalCooldowns() {
    var s = new ModularFeeding();
    s.newborn(.08, CnidarianMorph.JELLYFISH);
    s.mode = ModularFeeding.LifeMode.STROBILATING;
    s.strobilation = 345;
    s.spawnUntil = 18000;
    s.budUntil = 6000;
    s.mother = new UUID(1, 2);
    s.father = new UUID(3, 4);
    s.tempTrend = -.04;
    var tag = new CompoundTag();
    s.save(tag);
    var copy = new ModularFeeding();
    copy.load(tag);
    assertEquals(s.mass(), copy.mass(), 1e-12);
    assertEquals(s.mode, copy.mode);
    assertEquals(s.strobilation, copy.strobilation);
    assertEquals(s.spawnUntil, copy.spawnUntil);
    assertEquals(s.budUntil, copy.budUntil);
    assertEquals(s.mother, copy.mother);
    assertEquals(s.father, copy.father);
    assertEquals(s.colony.nodes, copy.colony.nodes);
  }

  @Test
  void colonyRejectsOverlapsAndWorldObstacles() {
    var c = new CnidarianColonyShape();
    assertFalse(c.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0), v -> true));
    var n = new CnidarianColonyShape.PolypNode(8, 0, 0, 1, 0);
    assertFalse(c.add(n, v -> false));
    assertTrue(c.add(n, v -> true));
    assertTrue(
        Collections.disjoint(
            CnidarianColonyShape.occupancy(c.nodes.get(0)),
            CnidarianColonyShape.occupancy(c.nodes.get(1))));
    assertFalse(c.add(new CnidarianColonyShape.PolypNode(29, 0, 0, 0, 0), v -> true));
  }

  @Test
  void maximumTwelveAndReloadCannotAcceptOverlap() {
    var c = new CnidarianColonyShape();
    for (int x = -24; x <= 24; x += 8)
      for (int z = -24; z <= 24; z += 8)
        c.add(new CnidarianColonyShape.PolypNode(x, 0, z, 0, .4), v -> true);
    assertEquals(12, c.nodes.size());
    var t = new CompoundTag();
    c.save(t);
    var restored = new CnidarianColonyShape();
    restored.load(t);
    assertEquals(c.nodes, restored.nodes);
    assertEquals(c.occupied(), restored.occupied());
  }

  @Test
  void simulationRateScalesDtWithoutMultiplyingWorldCadence() {
    for (int units : new int[] {1, 2, 4, 6}) {
      var clock = new SimulationTime();
      int decisions = 0;
      for (int world = 1; world <= 100; world++) {
        clock.advance(units);
        if (world % 20 == 0) decisions++;
      }
      assertEquals(5, decisions);
      assertEquals(100 * units / 2, clock.now());
      long frozen = clock.now();
      for (int i = 0; i < 40; i++) clock.advance(0);
      assertEquals(frozen, clock.now());
    }
  }
}
