package com.taremon.shores.guide;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;

class GuideHabitatTest {
  private static final GeneticProfile G=GeneticProfile.of(Genome17.baseline());
  private static final long SUB=SubstrateTraits.CONSOLIDATED.bit|SubstrateTraits.ROUGH.bit|
      SubstrateTraits.GRANULAR.bit|SubstrateTraits.MUDDY.bit;
  private HabitatProfiles.Inputs inputs(double temp,double moisture,double salt,double oxygen,
      double phyto,double algae,double detritus,double minerals,double zoo,double light,double cover,double metres) {
    return new HabitatProfiles.Inputs(true,temp,moisture,0,salt,oxygen,SUB,phyto,algae,
        detritus,minerals,zoo,light,.2,cover,metres);
  }
  private HabitatProfiles.Inputs good() { return inputs(.5,1,.5,.8,8,8,8,8,8,.7,.3,2); }
  private GuideHabitatAssessment.Local local(HabitatProfiles.Inputs i,double prey,double gullFood) {
    return new GuideHabitatAssessment.Local(i,true,true,true,true,.1,prey,gullFood);
  }
  @Test void abyssalWaterExcludesGullsWithoutAnInventedFoodSurvey() {
    var l=new GuideHabitatAssessment.Local(good(),true,false,false,true,40,Double.NaN,Double.NaN);
    var a=GuideHabitatAssessment.evaluate(ShoreGuilds.GULL_MORPH,l,G);
    assertTrue(a.complete()); assertEquals(0,a.result().score());
  }
  @Test void birdOnLandDoesNotRequireAquaticCellDepthLightSalinityOrOxygen() {
    var i=new HabitatProfiles.Inputs(false,.5,Double.NaN,0,Double.NaN,Double.NaN,0,
        Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,0,0,Double.NaN);
    var l=new GuideHabitatAssessment.Local(i,false,true,false,true,0,Double.NaN,.7);
    var a=GuideHabitatAssessment.evaluate(ShoreGuilds.GULL_MORPH,l,G);
    assertTrue(a.complete()); assertTrue(a.result().score()>0);
    assertEquals(HabitatProfiles.gull(HabitatProfiles.Context.ADULT,
        new HabitatProfiles.GullInputs(true,.5,true,true,true,.7,0,0,0,false),G),a.result());
  }
  @Test void unknownPreyIsNotAbsentPreyOrDefaultForaging() {
    var gull=GuideHabitatAssessment.evaluate(ShoreGuilds.GULL_MORPH,local(good(),0,Double.NaN),G);
    assertFalse(gull.complete()); assertTrue(gull.missing().contains("accessible prey"));
    var murex=GuideHabitatAssessment.evaluate(ShoreMorph.MUREX,local(good(),Double.NaN,0),G);
    assertFalse(murex.complete());
    var empty=GuideHabitatAssessment.evaluate(ShoreMorph.MUREX,local(good(),0,0),G);
    assertTrue(empty.complete()); assertEquals(0,empty.result().score());
  }
  @Test void zooCannotStandInForMurexPrey() {
    var a=GuideHabitatAssessment.evaluate(ShoreMorph.MUREX,local(good(),0,0),G);
    assertEquals(0,a.result().factors().get("food"));
    var b=GuideHabitatAssessment.evaluate(ShoreMorph.MUREX,local(good(),8,0),G);
    assertTrue(b.result().factors().get("food")>0);
  }
  @Test void everyShoreMorphUsesItsRuntimeProfileWithTheCorrectDietInputs() {
    for(var m:ShoreMorph.values()) {
      var a=GuideHabitatAssessment.evaluate(m,local(good(),3,.5),G);
      assertTrue(a.complete(),m.name());
      double prey=m==ShoreMorph.PRAWN||m==ShoreMorph.SEA_SLUG?8:
          LocalFeeding.preyPreference(m)>0?3:0;
      var expected=HabitatProfiles.evaluate(m,HabitatProfiles.Context.ADULT,
          inputs(.5,1,.5,.8,8,8,8,8,prey,.7,.3,2),G);
      assertEquals(expected,a.result(),m.name());
    }
  }
  @Test void everyFaunaMorphUsesItsRuntimeProfileIncludingVisiblePrey() {
    for(var m:FaunaMorph.values()) {
      var a=GuideHabitatAssessment.evaluate(m,local(good(),3,.5),G);
      assertTrue(a.complete(),m.name());
      assertEquals(FaunaHabitat.evaluate(m,HabitatProfiles.Context.ADULT,good(),G,3),a.result(),m.name());
    }
  }
  @Test void cnidariansCountZooplanktonAndAttachmentAsTheirRuntimeDoes() {
    for(var m:CnidarianMorph.values()) {
      var a=GuideHabitatAssessment.evaluate(m,local(good(),3,.5),G);
      var r=CnidarianHabitat.evaluate(m,m==CnidarianMorph.JELLYFISH,
          new CnidarianHabitat.Inputs(true,.5,1,.8,.5,0,.7,8,
              CnidarianHabitat.support(m,SUB),2),G);
      assertTrue(a.complete()); assertEquals(r.score(),a.result().score());
      assertEquals(r.factors(),a.result().factors());
    }
  }
  @Test void algaeRequireActualWaterNotHumidAir() {
    for(var m:AlgalMorph.values()) {
      var l=new GuideHabitatAssessment.Local(good(),false,true,true,true,0,0,0);
      assertEquals(0,GuideHabitatAssessment.evaluate(m,l,G).result().score());
      var a=GuideHabitatAssessment.evaluate(m,local(good(),0,0),G);
      assertTrue(a.complete());
      assertEquals(SettlementHabitat.physicalScore(SessileOrganism.Kind.MACROALGAE,m,true,
          true,.5,2,.5,.8,8,.7),a.result().score());
    }
  }
  @Test void foodAndMineralShortagesRemainLimitingEvenWithFavourableClimate() {
    var empty=inputs(.5,1,.5,.8,0,0,0,0,0,.7,.3,2);
    assertEquals(0,GuideHabitatAssessment.evaluate(CnidarianMorph.JELLYFISH,local(empty,0,0),G).result().score());
    assertEquals(0,GuideHabitatAssessment.evaluate(AlgalMorph.ULVA,local(empty,0,0),G).result().score());
    assertEquals(0,GuideHabitatAssessment.evaluate(ShoreGuilds.BORING_SPONGE,local(empty,0,0),G).result().score());
  }
  @Test void unknownLightIsNotSilentlyDroppedFromAnOtherwiseHighScore() {
    var i=inputs(.5,1,.5,.8,8,8,8,8,8,Double.NaN,.3,2);
    var a=GuideHabitatAssessment.evaluate(CnidarianMorph.JELLYFISH,local(i,3,.5),G);
    assertFalse(a.complete()); assertTrue(a.missing().contains("light"));
  }
  @Test void unknownOxygenAndUnknownLivingCoverAreNotFavourableDefaults() {
    var i=inputs(.5,1,.5,.8,8,8,8,8,8,.7,Double.NaN,2);
    var l=new GuideHabitatAssessment.Local(i,true,true,false,true,.1,3,.5);
    var a=GuideHabitatAssessment.evaluate(ShoreMorph.CLAM,l,G);
    assertFalse(a.complete()); assertTrue(a.missing().contains("oxygen"));
    assertTrue(a.missing().contains("living cover"));
  }
  @Test void spongeCountsOxygenAndItsActualMixedFoodSupply() {
    var a=GuideHabitatAssessment.evaluate(ShoreGuilds.BORING_SPONGE,local(good(),0,0),G);
    var expected=SpongeHabitat.evaluate(true,true,true,.5,2,.5,.8,8,8,G);
    assertTrue(a.complete()); assertEquals(expected.factors(),a.result().factors());
    var i=inputs(.5,1,.5,0,8,8,8,8,8,.7,.3,2);
    assertEquals(0,GuideHabitatAssessment.evaluate(ShoreGuilds.BORING_SPONGE,local(i,0,0),G).result().score());
  }
  @Test void airBreathingWhalesDoNotNeedDissolvedOxygenButFishDo() {
    var i=inputs(.5,1,.5,Double.NaN,8,8,8,8,8,.7,.3,2);
    var l=new GuideHabitatAssessment.Local(i,true,true,false,true,2,3,.5);
    var whale=GuideHabitatAssessment.evaluate(FaunaMorph.BLUE_WHALE,l,G);
    assertTrue(whale.complete()); assertTrue(whale.result().score()>0);
    assertFalse(GuideHabitatAssessment.evaluate(FaunaMorph.FORAGER_FISH,l,G).complete());
    assertEquals(1,whale.result().factors().get("oxygen"));
  }
  @Test void unsupportedBiologyNeverFallsBackToLightAndMinerals() {
    for(var m:PlanktonMorph.values()) {
      var a=GuideHabitatAssessment.evaluate(m,local(good(),3,.5),G);
      assertFalse(a.complete()); assertTrue(a.missing().contains("no complete habitat profile in simulation"));
    }
    var a=GuideHabitatAssessment.evaluate(com.taremon.shores.reef.ReefSymbiontMorph.REEF_SYMBIONT,local(good(),3,.5),G);
    assertFalse(a.complete());
  }
  @Test void everyCatalogAdultIsClassifiedWithoutANumericGenericFallback() {
    for(var entry:GuideCatalog.ENTRIES.values()) if(!entry.young()) {
      var a=GuideHabitatAssessment.evaluate(entry.morph(),local(good(),3,.5),G);
      if(entry.morph() instanceof PlanktonMorph || entry.morph()==com.taremon.shores.reef.ReefSymbiontMorph.REEF_SYMBIONT)
        assertFalse(a.complete(),entry.key());
      else assertTrue(a.complete(),entry.key());
      assertTrue(Double.isFinite(a.result().score()));
    }
  }
}
