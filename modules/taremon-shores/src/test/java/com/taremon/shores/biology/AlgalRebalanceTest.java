package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.*;
import org.junit.jupiter.api.Test;

class AlgalRebalanceTest {
  @Test void lowerAlgalThresholdsStillRequirePaidMassMaturityAndSupportWithoutRelaxingCorals() {
    var o=MacroalgaeNight076Test.plant(AlgalMorph.ULVA);
    o.maturity=1;o.health=.60;o.energy=.40;o.happiness=.30;
    assertTrue(o.recruitmentPrepared());
    var coral=new SessileOrganism(new UUID(1,1),1,0,1,SessileOrganism.Kind.CORAL);
    coral.maturity=1;coral.biomass=4;coral.health=o.health;coral.energy=o.energy;coral.happiness=o.happiness;
    assertFalse(coral.recruitmentPrepared());assertEquals(6000,coral.reproductionPeriod());
    o.attachmentValid=false;assertFalse(o.recruitmentPrepared());o.attachmentValid=true;
    o.maturity=.99;assertFalse(o.recruitmentPrepared());o.maturity=1;
    o.biomass=.5;assertFalse(o.recruitmentPrepared());o.biomass=1;
    o.health=.54;assertFalse(o.recruitmentPrepared());o.health=.60;
    o.energy=.34;assertFalse(o.recruitmentPrepared());
  }
  @Test void inspectorAndExistingSaveProgressUseTheSameAlgalReproductiveClock() {
    var o=MacroalgaeNight076Test.plant(AlgalMorph.ULVA);
    o.reproductionProgress=1200;
    assertEquals(2400,o.reproductionPeriod());assertEquals(.5,o.reproductivePhase());
    assertEquals(.5,BiologyInspection.summary(o).get("reproductivePhase").getAsDouble());
    assertEquals(.5,SessileOrganism.load(o.save()).reproductivePhase());
    o.reproductionProgress=6000;
    assertEquals(1,SessileOrganism.load(o.save()).reproductivePhase(),"Existing progress is preserved and displayed safely");
  }
  @Test void betterNutrientAffinityAndMineralYieldRemainFiniteAndFullyAccounted() {
    assertEquals(0,AlgalPhysiology.nutrient(0));
    assertEquals(.5,AlgalPhysiology.nutrient(10));
    assertTrue(AlgalPhysiology.nutrient(10)>CellResources.normalize(10));
    var a=MacroalgaeNight076Test.water();a.abiotic=1.5;
    var b=MacroalgaeNight076Test.water();b.abiotic=1.5;
    var improved=new ProducerFlux();var old=new ProducerFlux();
    improved.photosynthesis(a,10,BiologyRates.get("macroalgae_abiotic_cost_per_biomass"));
    old.photosynthesis(b,10,.2);
    assertEquals(10,improved.growth,1e-12);assertEquals(7.5,old.growth,1e-12);
    assertEquals(1.5,improved.cost,1e-12);assertEquals(0,a.abiotic,1e-12);
    assertEquals(improved.growth-improved.cost,improved.externalFixation,1e-12);
    assertEquals(0,SettlementHabitat.physicalScore(SessileOrganism.Kind.MACROALGAE,
        AlgalMorph.ULVA,true,true,14./42,3,.5,.9,0,.7));
  }
  @Test void allSevenMorphsProduceTheirFirstPaidPropaguleUnderModerateControlledDayNightConditions() {
    for(var morph:AlgalMorph.values()) {
      var store=new BiologyStore(new UUID(20261023,morph.ordinal()));
      var o=store.spawn(0,SessileOrganism.Kind.MACROALGAE);
      o.algalMorph=morph;o.genetics.set(Genome17.baseline());
      var c=MacroalgaeNight076Test.water();SessilePropagule released=null;int birth=0;
      for(int t=0;t<16800;t+=20) {
        // Explicit ventilated, replenished boundary; this is not a closed ecosystem calibration.
        c.oxygen=.9;c.abiotic=10;
        o.advance(c,20,0,t%5600<2800?.7:0,1,14./42,3);
        if(o.recruitmentPrepared())
          o.reproductionProgress=Math.min(o.reproductionPeriod(),o.reproductionProgress+20*
              SettlementHabitat.physicalScore(o.kind,morph,true,true,14./42,3,c.salinity,c.oxygen,c.abiotic,.7));
        if(o.reproductionProgress>=o.reproductionPeriod()) {
          double before=o.biomass;
          released=store.release(o,0,.5,.3,.5,t*2L);birth=t+20;
          assertNotNull(released,morph.name());assertEquals(before,o.biomass+released.mass,1e-12);
          assertEquals(.125,released.mass);assertEquals(2,released.visual().kind());break;
        }
      }
      assertNotNull(released,"Natural maturation/reserves must lead to a real paid release: "+morph);
      System.out.printf("ALGAE_REBALANCE morph=%s first_paid_release_ticks=%d mass=%.6f energy=%.6f%n",morph,birth,o.biomass,o.energy);
    }
  }
  @Test void improvedAlgalGrowthClosesTheMatterLedgerAcrossLightAndDarkUpdates() {
    for(var morph:AlgalMorph.values()) {
      var o=MacroalgaeNight076Test.plant(morph);var c=MacroalgaeNight076Test.water();
      double before=c.mass()+o.biomass,fixation=0;
      for(int t=0;t<5600*2;t+=20) {
        o.advance(c,20,0,t%5600<2800?.7:0,1,14./42,3);
        fixation+=o.producerFlux.externalFixation;
      }
      assertEquals(before+fixation,c.mass()+o.biomass,1e-9,morph.name());
    }
  }
}
