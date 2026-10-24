package com.taremon.shores.biology;

import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.environmentmodule.ocean.Seawater;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

/** Integration contracts for current ocean units, identity, inherited algae and finite births. */
class Ecology019Test {
  private static final ShoreMorph[] SHRIMP = {
    ShoreMorph.CHONKY_SHRIMP, ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH
  };

  private static double t(double c) {
    return (c + 2) / 42;
  }

  private HabitatProfiles.Inputs inputs(double c, double ppt, double relative, double metres) {
    return new HabitatProfiles.Inputs(
        true, t(c), 1, relative, ppt / 70, 1, -1L, 100, 100, 100, 100, 100, .5, 0, 0, metres);
  }

  @Test
  void actualOceanCalibrationAndComfortPlateau() {
    assertEquals(19, Seawater.celsius(.5));
    assertEquals(45.5, .65 * Seawater.SALINITY_SCALE);
    var p = EnvironmentalNiche.of("PRAWN");
    assertEquals(1, p.temperature(t(12), 1));
    assertEquals(1, p.temperature(t(22), 1));
    assertEquals(1, p.salt(.5, 1));
    assertTrue(p.salt(.65, 1) < 1);
    assertEquals(0, p.salt(1, 1));
    assertSame(p, EnvironmentalNiche.of("PRAWN"));
  }

  @Test
  void anchorRelativeDepthCannotChangeAnyRuntimeAnimalScore() {
    var genes = GeneticProfile.of(Genome17.baseline());
    for (var m : ShoreMorph.values()) {
      var a =
          HabitatProfiles.evaluate(
              m, HabitatProfiles.Context.ADULT, inputs(19, 35, .02, 12), genes);
      var b =
          HabitatProfiles.evaluate(
              m, HabitatProfiles.Context.ADULT, inputs(19, 35, .98, 12), genes);
      assertEquals(a, b, m.name());
    }
    for (var m : FaunaMorph.values())
      assertEquals(
          FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, inputs(10, 35, .02, 40), genes),
          FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, inputs(10, 35, .98, 40), genes),
          m.name());
  }

  @Test
  void freshwaterCrayfishAndMarineMantisCannotShareASaltOptimum() {
    var c = EnvironmentalNiche.of("CRAYFISH");
    var m = EnvironmentalNiche.of("MANTIS_SHRIMP");
    assertEquals(1, c.salt(0, 1));
    assertEquals(0, c.salt(.5, 1));
    assertEquals(1, m.salt(.5, 1));
    assertEquals(0, m.salt(0, 1));
    assertFalse(ShoreMorph.CRAYFISH.dispersiveLarva());
    assertTrue(ShoreMorph.PRAWN.dispersiveLarva());
    assertFalse(ShoreMorph.PRAWN.predatoryShrimp());
    assertFalse(ShoreMorph.PRAWN.territorialShrimp());
  }

  @Test
  void everyShrimpPairMustMatchMorphWhileExistingBivalvePolicyRemains() {
    for (var a : SHRIMP)
      for (var b : SHRIMP) assertEquals(a == b, a.sameBreedingMorph(b), a + " / " + b);
    assertTrue(ShoreMorph.CLAM.sameBreedingMorph(ShoreMorph.MUSSEL));
  }

  @Test
  void paidShrimpClutchRetainsMorphGenomeAndBirthIndexAcrossReloads() {
    for (var morph : SHRIMP) {
      var brood =
          new BroodRecord(
              UUID.randomUUID(),
              UUID.randomUUID(),
              UUID.randomUUID(),
              BroodRecord.Kind.CHONKY,
              Genome17.baseline(),
              Genome17.legacy(12),
              4,
              1,
              true);
      brood.retainMorph(morph);
      brood.development = 1;
      var weights = new LinkedHashMap<ShoreMorph, Double>();
      for (var option : SHRIMP) weights.put(option, 1.);
      double paid = 0;
      for (int i = 0; i < 4; i++) {
        for (int save = 0; save < 4; save++) brood = BroodRecord.load(brood.save());
        var child = brood.next(weights).orElseThrow();
        assertEquals(morph, child.morph());
        var same = brood.next(weights).orElseThrow();
        assertEquals(child.id(), same.id());
        assertEquals(child.genome().save(), same.genome().save());
        paid += child.mass();
        brood.consume(child);
        var consumedBrood = brood;
        assertThrows(IllegalStateException.class, () -> consumedBrood.consume(child));
      }
      assertEquals(1, paid, 1e-12);
      assertEquals(0, brood.mass, 1e-12);
      assertTrue(brood.next(weights).isEmpty());
    }
  }

  @Test
  void legacyChonkyClutchMigratesToChonkyWithoutSpendingMass() {
    var b =
        new BroodRecord(
            UUID.randomUUID(),
            null,
            null,
            BroodRecord.Kind.CHONKY,
            Genome17.baseline(),
            Genome17.baseline(),
            2,
            .5,
            true);
    var n = b.save();
    n.remove("RetainedMorph");
    n.putInt("BiologyVersion", 1);
    var restored = BroodRecord.load(n);
    assertEquals(ShoreMorph.CHONKY_SHRIMP.id(), restored.retainedMorph());
    assertEquals(.5, restored.mass);
    assertFalse(restored.permits(ShoreMorph.PRAWN));
  }

  @Test
  void algaeCarryTheirMorphThroughPaidPropagulesAndPersistentSettlement() {
    for (var morph : AlgalMorph.values()) {
      var store = new BiologyStore(UUID.randomUUID());
      var parent = store.spawn(0, SessileOrganism.Kind.MACROALGAE);
      parent.algalMorph = morph;
      parent.biomass = 5;
      parent.maturity = 1;
      parent.reproductionProgress = 6000;
      var p = store.release(parent, 0, 0, .1, 0, 0);
      assertNotNull(p);
      assertEquals(morph, p.algalMorph);
      assertEquals(5, parent.biomass + p.mass, 1e-12);
      assertEquals(morph, SessileOrganism.load(parent.save()).algalMorph);
      assertEquals(morph, SessilePropagule.load(p.save(), 0).algalMorph);
      p.goalCell = 0;
      var child = store.settle(p, new SpatialEcosystem.Support(0, 0, 1, 0, 0, 0));
      assertNotNull(child);
      assertEquals(morph, child.algalMorph);
      assertEquals(p.genetics.genome().save(), child.genetics.genome().save());
      assertEquals(5, parent.biomass + child.biomass, 1e-12);
    }
  }

  @Test
  void everyAlgaStopsPhotosynthesisInDarknessWithoutLosingMatter() {
    for (var morph : AlgalMorph.values()) {
      var cell = new CellResources(1);
      cell.aquatic = cell.known = cell.oxygenKnown = true;
      cell.oxygen = 1;
      cell.salinity = .5;
      cell.abiotic = 100;
      var alga = new SessileOrganism(UUID.randomUUID(), 1, 0, 1, SessileOrganism.Kind.MACROALGAE);
      alga.algalMorph = morph;
      double before = cell.mass() + alga.biomass;
      alga.advance(cell, 100, 1, 0, 1, t(12));
      assertEquals(0, alga.producerFlux.growth);
      assertEquals(0, alga.producerFlux.oxygenProduced);
      assertEquals(before, cell.mass() + alga.biomass, 1e-9);
    }
  }

  @Test
  void deepConsumersNeedColdWaterAndPhysicalDepthButNotSunlight() {
    var genes = GeneticProfile.of(Genome17.baseline());
    for (var m : new FaunaMorph[] {FaunaMorph.DEEP_HAGFISH, FaunaMorph.DEEP_SEA_CUCUMBER}) {
      var a = inputs(4, 35, .9, 60);
      assertTrue(FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, a, genes).score() > 0);
      assertEquals(
          0,
          FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, inputs(4, 35, .9, 0), genes)
              .score());
      assertEquals(
          0,
          FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, inputs(30, 35, .9, 60), genes)
              .score());
      assertEquals(0, LocalFeeding.preference(m, LocalFeeding.Food.MACROALGAE));
    }
  }

  @Test
  void shellChoreographyHasContinuousPickupAndReturn() {
    Vec3 start = new Vec3(.1, .4, 0), previous = SceneMotion.shellOffset(0, start, 30);
    assertEquals(start, previous);
    for (int i = 1; i <= 640; i++) {
      var next = SceneMotion.shellOffset(i / 640., start, 30);
      assertTrue(next.distanceTo(previous) < .03);
      previous = next;
    }
    assertEquals(start, previous);
    assertEquals(10, CoordinatedScene.Kind.values().length);
    assertEquals(0, SceneMotion.abdomen(0));
    assertEquals(0, SceneMotion.abdomen(1));
    assertTrue(SceneMotion.abdomen(.4) > .9);
  }

  @org.junit.jupiter.api.Test
  void algalSettlementUsesActualDepthAndMorphSpecificSupports() {
    long rock = com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CONSOLIDATED.bit,
        sand = com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR.bit;
    org.junit.jupiter.api.Assertions.assertTrue(AlgalMorph.FUCUS.support(rock));
    org.junit.jupiter.api.Assertions.assertFalse(AlgalMorph.FUCUS.support(sand));
    org.junit.jupiter.api.Assertions.assertTrue(AlgalMorph.ULVA.support(sand));
    double t = (12 + 2) / 42.;
    org.junit.jupiter.api.Assertions.assertTrue(
        SettlementHabitat.physicalScore(
                SessileOrganism.Kind.MACROALGAE, AlgalMorph.FUCUS, true, true, t, 2, .5, .8, 10, 1)
            > 0);
    org.junit.jupiter.api.Assertions.assertEquals(
        0,
        SettlementHabitat.physicalScore(
            SessileOrganism.Kind.MACROALGAE, AlgalMorph.FUCUS, true, true, t, 40, .5, .8, 10, 1));
  }
}
