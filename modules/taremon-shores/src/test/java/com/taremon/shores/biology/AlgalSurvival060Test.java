package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class AlgalSurvival060Test {
  private CellResources water(double salt) {
    var c = new CellResources(7);
    c.aquatic = c.known = c.oxygenKnown = true;
    c.salinity = salt;
    c.oxygen = .9999;
    c.abiotic = 7.13;
    return c;
  }

  private SessileOrganism plant(AlgalMorph morph) {
    var o = new SessileOrganism(new UUID(1, 2), 1, 0, 7, SessileOrganism.Kind.MACROALGAE);
    o.algalMorph = morph;
    return o;
  }

  @Test
  void salinityStressDoesNotImposeTheOldHalfDayDeathDeadline() {
    for (var morph : AlgalMorph.values()) {
      var c = water(.0004346664712505472);
      var o = plant(morph);
      o.biomass = .853034618419824;
      o.health = .03309999999999917;
      o.energy = .7356029655996337;
      for (int t = 0; t < 5600; t += 20) o.advance(c, 20, 0, .3, 1, 14. / 42, 3);
      assertTrue(
          o.health > 0 && o.biomass > .001,
          "Critically stressed saved algae remains living after a local day: " + morph);
      assertTrue(o.health < .0331, "Unsuitable fresh water is not silently made suitable");
      assertTrue(c.abiotic >= 0 && c.oxygen >= 0);
    }
  }

  @Test
  void morphSaturationControlsActualPhotosynthesisNotOnlyTheInspectorScore() {
    for (var morph : AlgalMorph.values()) {
      var a = plant(morph);
      var b = plant(morph);
      var ca = water(.5);
      var cb = water(.5);
      a.advance(ca, 20, 0, morph.lightSaturation, 1, 14. / 42, 3);
      b.advance(cb, 20, 0, 1, 1, 14. / 42, 3);
      assertEquals(
          b.producerFlux.growth,
          a.producerFlux.growth,
          1e-12,
          "Light utilization matches declared morph saturation: " + morph);
    }
  }

  @Test
  void improvingSalinityAllowsRealRecoveryWithoutRewritingTheSave() {
    var fresh = plant(AlgalMorph.FUCUS);
    var sea = plant(AlgalMorph.FUCUS);
    fresh.health = sea.health = .0331;
    var a = water(.000434);
    var b = water(.5);
    for (int t = 0; t < 5600; t += 20) {
      fresh.advance(a, 20, 0, .3, 1, 14. / 42, 3);
      sea.advance(b, 20, 0, .3, 1, 14. / 42, 3);
    }
    assertTrue(sea.health > .0331);
    assertTrue(sea.health > fresh.health);
  }

  @Test
  void dislodgingOrDryingStillCausesPhysicalMortality() {
    var a = plant(AlgalMorph.ULVA);
    var c = water(.5);
    c.aquatic = false;
    a.attachmentValid=false;
    a.advance(c, 4000, 0, 1, 1, 14. / 42, 3);
    assertEquals(0, a.health);
  }

  @Test
  void noFrondSharesTheSameFourPositionsWithAReversedDuplicate() {
    var quads = new ArrayList<float[]>();
    AlgalGeometry.emit(
        new BiologyNetwork.Individual(
            new UUID(1, 2), (byte) 0, 7, 0, 0, 0, (byte) 1, 1, 1, (byte) 4, 1, (byte) 1),
        (g, c, t, m, x, u) -> quads.add(x));
    assertEquals(3, quads.size());
    var signatures = new HashSet<String>();
    for (var q : quads) {
      var points = new ArrayList<String>();
      for (int i = 0; i < 4; i++) points.add(q[i * 3] + "," + q[i * 3 + 1] + "," + q[i * 3 + 2]);
      Collections.sort(points);
      assertTrue(signatures.add(points.toString()), "No coincident opposite winding");
    }
  }
}
