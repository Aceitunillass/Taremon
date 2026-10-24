package com.taremon.shores.fauna;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;

class FaunaContractTest {
  private HabitatProfiles.Inputs inputs(
      double wet, double oxygen, double depth, double light, long substrate) {
    return new HabitatProfiles.Inputs(
        true, .5, wet, depth, .65, oxygen, substrate, 10, 10, 10, 10, 10, light, 1);
  }

  @Test
  void sharedGuilds() {
    ShoreGuilds.bootstrap();
    assertSame(ShoreGuilds.CRAB, ShoreGuilds.HERMIT_CRAB);
    assertSame(ShoreGuilds.SYNGNATHID, FaunaMorph.SEAHORSE.guild());
    assertNotSame(ShoreGuilds.CRAB, FaunaMorph.SEAHORSE.guild());
    assertSame(FaunaMorph.SEA_STAR.guild(), FaunaMorph.SEA_CUCUMBER.guild());
    assertEquals("taremon_shores:hermit_crab", FaunaMorph.SHORE_CRAB.guild().id());
  }

  @Test
  void hardGates() {
    var g = GeneticProfile.of(Genome17.baseline());
    for (var m : FaunaMorph.values()) {
      assertEquals(
          0,
          FaunaHabitat.evaluate(
                  m,
                  HabitatProfiles.Context.ADULT,
                  inputs(.2, .8, .4, .5, SubstrateTraits.GRANULAR.bit),
                  g)
              .score());
      if (m != FaunaMorph.BLUE_WHALE)
        assertEquals(
            0,
            FaunaHabitat.evaluate(
                    m,
                    HabitatProfiles.Context.ADULT,
                    inputs(1, .01, .4, .5, SubstrateTraits.GRANULAR.bit),
                    g)
                .score());
    }
  }

  @Test
  void independentDepthLight() {
    var g = GeneticProfile.of(Genome17.baseline());
    var a =
        FaunaHabitat.evaluate(
            FaunaMorph.SEA_STAR, HabitatProfiles.Context.ADULT, inputs(1, .8, .4, 0, 0), g, 10);
    var b =
        FaunaHabitat.evaluate(
            FaunaMorph.SEA_STAR, HabitatProfiles.Context.ADULT, inputs(1, .8, .9, 0, 0), g, 10);
    assertTrue(a.score() > b.score());
    assertEquals(a.factors().get("light"), b.factors().get("light"));
  }

  @Test
  void sedimentAndRefuge() {
    assertEquals(1, FaunaHabitat.sediment(SubstrateTraits.MUDDY.bit));
    assertEquals(.12, FaunaHabitat.sediment(SubstrateTraits.ROUGH.bit));
    var g = GeneticProfile.of(Genome17.baseline());
    var i = inputs(1, .8, .3, .5, SubstrateTraits.GRANULAR.bit);
    i =
        new HabitatProfiles.Inputs(
            true, .5, 1, .3, .65, .8, SubstrateTraits.GRANULAR.bit, 10, 0, 10, 10, 10, .5, 0);
    assertTrue(
        FaunaHabitat.evaluate(FaunaMorph.SHORE_CRAB, HabitatProfiles.Context.BABY, i, g).score()
            < FaunaHabitat.evaluate(FaunaMorph.SHORE_CRAB, HabitatProfiles.Context.ADULT, i, g)
                .score());
  }

  @Test
  void conservedDigestion() {
    var c = new CellResources(0);
    c.detritus = 2;
    var m = new AnimalMetabolism();
    double before = c.mass() + m.reserve;
    c.detritus -= .3;
    m.ingest(c, .3, .35);
    assertEquals(before, c.mass() + m.reserve, 1e-10);
    assertTrue(c.abiotic > 0);
  }

  @Test
  void finiteReloadableCohort() {
    var g = Genome17.baseline();
    var b =
        new BroodRecord(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            BroodRecord.Kind.ECHINODERM,
            g,
            g,
            4,
            1,
            true);
    b.development = 1;
    double paid = 0;
    var ids = new HashSet<UUID>();
    while (b.consumed < 4) {
      b = BroodRecord.load(b.save());
      var child =
          b.next(Map.of(FaunaMorph.SEA_STAR, 1., FaunaMorph.SEA_CUCUMBER, 1.)).orElseThrow();
      assertTrue(ids.add(child.id()));
      paid += child.mass();
      b.consume(child);
    }
    assertEquals(1, paid, 1e-10);
    assertEquals(0, b.mass, 1e-10);
    assertTrue(b.next(Map.of(FaunaMorph.SEA_STAR, 1.)).isEmpty());
  }

  @Test
  void realHatchingEligibilityAndWeightedThreeMorphProportions() {
    assertTrue(HatchingEnvironment.eligible(BroodRecord.Kind.HERMIT, ShoreMorph.HERMIT_CRAB));
    assertTrue(HatchingEnvironment.eligible(BroodRecord.Kind.HERMIT, FaunaMorph.SHORE_CRAB));
    assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.HERMIT, FaunaMorph.SEAHORSE));
    assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.SYNGNATHID, FaunaMorph.SHORE_CRAB));
    assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.SYNGNATHID, ShoreMorph.HERMIT_CRAB));
    assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.HERMIT, FaunaMorph.SEA_STAR));
    for (var m : List.of(FaunaMorph.SEA_STAR, FaunaMorph.SEA_CUCUMBER))
      assertTrue(HatchingEnvironment.eligible(BroodRecord.Kind.ECHINODERM, m));
    assertTrue(HatchingEnvironment.eligible(BroodRecord.Kind.SYNGNATHID, FaunaMorph.SEAHORSE));
    var weights = new LinkedHashMap<com.taremon.anchorlib.identity.Morph, Double>();
    weights.put(ShoreMorph.HERMIT_CRAB, 1.);
    weights.put(FaunaMorph.SHORE_CRAB, .6);
    weights.put(FaunaMorph.SEAHORSE, .3);
    var count = new HashMap<com.taremon.anchorlib.identity.Morph, Integer>();
    var rand = new Random(421);
    for (int n = 0; n < 1000; n++) {
      var g = Genome17.baseline();
      var b =
          new BroodRecord(
              new UUID(rand.nextLong(), rand.nextLong()),
              null,
              null,
              BroodRecord.Kind.HERMIT,
              g,
              g,
              4,
              1,
              true);
      b.development = 1;
      for (int i = 0; i < 4; i++) {
        var child = b.next(weights).orElseThrow();
        assertEquals(child, BroodRecord.load(b.save()).next(weights).orElseThrow());
        count.merge(child.morph(), 1, Integer::sum);
        b.consume(child);
      }
    }
    for (var e : weights.entrySet())
      assertEquals(e.getValue() / 1.9, count.get(e.getKey()) / 4000., .025);
  }
}
