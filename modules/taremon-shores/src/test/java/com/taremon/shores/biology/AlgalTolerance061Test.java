package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;

class AlgalTolerance061Test {
  private SessileOrganism alga() {
    var o = new SessileOrganism(new UUID(1, 2), 1, 0, 7, SessileOrganism.Kind.MACROALGAE);
    o.algalMorph = AlgalMorph.PALMARIA;
    o.health = .5;
    o.energy = .9;
    o.biomass = 1;
    return o;
  }

  private CellResources water(double salt) {
    var c = new CellResources(7);
    c.aquatic = c.known = c.oxygenKnown = true;
    c.salinity = salt;
    c.oxygen = 1;
    c.abiotic = 100;
    return c;
  }

  @Test
  void suboptimalButTolerableMarineWaterAllowsTissueRepairWhileFreshWaterStillStresses() {
    var marine = alga();
    var fresh = alga();
    var a = water(.55);
    var b = water(.001);
    for (int t = 0; t < 400; t += 20) {
      marine.advance(a, 20, 0, .3, 1, 14. / 42, 3);
      fresh.advance(b, 20, 0, .3, 1, 14. / 42, 3);
    }
    assertTrue(marine.health > .5, "Preference shoulder must not mean continuous poisoning");
    assertTrue(fresh.health < .5, "Marine tissue is not made immune to very fresh water");
    assertTrue(marine.biomass > 0 && a.abiotic >= 0 && a.oxygen >= 0);
  }
}
