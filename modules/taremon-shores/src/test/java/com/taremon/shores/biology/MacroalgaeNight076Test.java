package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.environmentmodule.sky.SolarClimate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;

class MacroalgaeNight076Test {
  static SessileOrganism plant(AlgalMorph morph) {
    var o = new SessileOrganism(new UUID(76, morph.ordinal()), 1, 0, 76,
        SessileOrganism.Kind.MACROALGAE);
    o.genetics.set(Genome17.baseline());
    o.algalMorph = morph;
    return o;
  }
  static CellResources water() {
    var c = new CellResources(76);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.salinity = .5;
    c.oxygen = .9;
    c.abiotic = 40;
    return c;
  }
  @Test void controlledHealthyNightDoesNotKillAnImmersedMarineColony() {
    for (var morph : AlgalMorph.values()) {
      var o = plant(morph); var c = water();
      for (int t=0;t<2800;t+=20) o.advance(c,20,0,0,1,14./42,3);
      System.out.printf(java.util.Locale.ROOT,
          "ALGAE076_NIGHT morph=%s health=%.8f energy=%.8f biomass=%.8f oxygen=%.8f%n",
          morph,o.health,o.energy,o.biomass,c.oxygen);
      assertTrue(o.health>.9 && o.biomass>.8,"Ordinary dark half-day: "+morph);
      assertEquals(0,o.producerFlux.growth,0,"Darkness cannot fix organic mass");
      assertTrue(o.producerFlux.oxygenConsumed>=0 && o.producerFlux.oxygenProduced==0);
    }
  }
  @Test void finiteMoistureAndSaveMigration() {
    var o=plant(AlgalMorph.FUCUS);var c=water();o.waterContact=false;
    for(int tick=0;tick<2800;tick+=20)o.advance(c,20,0,0,1,14./42,3);
    assertTrue(o.health>.9 && o.hydration>.2 && o.hydration<1);
    var loaded=SessileOrganism.load(o.save());
    assertEquals(o.hydration,loaded.hydration,1e-12);
    o.waterContact=true;o.advance(c,1000,0,.5,1,14./42,3);
    assertTrue(o.hydration>.95);
    o.waterContact=false;
    for(int tick=0;tick<100000;tick+=20)o.advance(c,20,0,1,1,14./42,3);
    assertTrue(o.health<.01,"Protection is finite, never immunity to drying");
    var legacy=o.save();legacy.remove("AlgalHydration");
    assertEquals(1,SessileOrganism.load(legacy).hydration);
  }
  @Test void multipleCyclesRetainLivingTissueWithAvailableResources() {
    for(var morph:AlgalMorph.values()) {
      var o=plant(morph);var c=water();c.abiotic=100;
      for(int tick=0;tick<5600*5;tick+=20) {
        o.advance(c,20,0,tick%5600<2800 ? .7 : 0,1,14./42,3);
        c.oxygen=.9; // A specified ventilated-water boundary, never an unreported closed oxygen source.
      }
      assertTrue(o.health>.8 && o.biomass>.5,"Five cycles: "+morph);
    }
  }
  @Test void replaySeparatesDarknessFromEmersionAndOxygenShortage() {
    for (String scenario : new String[]{"marine-night","air-night","anoxic-night","fresh-night"}) {
      var o=plant(AlgalMorph.ULVA);var c=water();
      if(scenario.equals("air-night"))c.aquatic=false;
      if(scenario.equals("anoxic-night"))c.oxygen=0;
      if(scenario.equals("fresh-night"))c.salinity=0;
      for(int t=0;t<5600;t+=20)o.advance(c,20,0,0,1,14./42,3);
      System.out.printf(java.util.Locale.ROOT,
          "ALGAE076_DIAGNOSIS scenario=%s health=%.8f energy=%.8f biomass=%.8f%n",
          scenario,o.health,o.energy,o.biomass);
      if(scenario.equals("marine-night"))assertTrue(o.health>.9);
      if(scenario.equals("air-night"))assertTrue(o.health>.8,"Retained moisture protects a single dark low tide");
    }
  }
}
