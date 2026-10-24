package com.taremon.shores.biology;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AlgalRecruitmentRegressionTest {
  @Test void releaseUsesWaterNearTheHoldfastWhenTheOldSiteIsAboveShallowWater() {
    for(var face:net.minecraft.core.Direction.values()) {
      var chosen=SessileReproduction.releaseSite(0,0,0,face,1.3,p->p.length()<=.75 && p.length()>=.25);
      assertNotNull(chosen);assertEquals(.3,chosen.length(),1e-12);
      assertEquals(face.getStepX()*.3,chosen.x,1e-12);
      assertEquals(face.getStepY()*.3,chosen.y,1e-12);
      assertEquals(face.getStepZ()*.3,chosen.z,1e-12);
    }
  }
  @Test void validOriginalReleasePositionIsPreservedAndObstructionDoesNotConsumeAnything() {
    int[] queries={0};
    var original=SessileReproduction.releaseSite(0,0,0,net.minecraft.core.Direction.UP,1.3,p->{queries[0]++;return true;});
    assertEquals(1.3,original.y);assertEquals(1,queries[0]);
    queries[0]=0;
    assertNull(SessileReproduction.releaseSite(0,0,0,net.minecraft.core.Direction.UP,1.3,p->{queries[0]++;return false;}));
    assertEquals(5,queries[0],"Bounded local search");
  }
  @Test void ordinaryDayNightGrowthCanActuallyReachReproductiveReadiness() {
    for(var morph:AlgalMorph.values()) {
      var o=MacroalgaeNight076Test.plant(morph);
      var c=MacroalgaeNight076Test.water();
      double progress=0,maxEnergy=0;boolean ready=false;
      for(int t=0;t<5600*20;t+=20) {
        c.oxygen=.9;c.abiotic=40;
        o.advance(c,20,0,t%5600<2800?.7:0,1,14./42,3);
        if(o.age>=6000)maxEnergy=Math.max(maxEnergy,o.energy);
        if(o.recruitmentPrepared()){ready=true;progress+=20;}
      }
      System.out.printf("RECRUITMENT morph=%s ready=%s progress=%.2f energy=%.5f maxMatureEnergy=%.5f mass=%.5f health=%.5f happiness=%.5f%n",morph,ready,progress,o.energy,maxEnergy,o.biomass,o.health,o.happiness);
      assertTrue(progress>=6000,"Healthy alga must be able to accumulate a paid reproduction cycle: "+morph);
    }
  }
}
