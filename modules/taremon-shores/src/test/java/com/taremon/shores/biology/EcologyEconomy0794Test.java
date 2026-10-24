package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.organism.WellbeingProgress;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EcologyEconomy0794Test {
  @Test void foodAndWasteCloseTheMatterLedgerEvenWhenReservesAreFull() {
    for (double reserve : new double[] {0,.25,3.99,4}) for (double efficiency : new double[] {0,.45,.7,1}) {
      var c=MacroalgaeNight076Test.water();var m=new AnimalMetabolism();m.reserve=reserve;
      double before=c.mass()+reserve;
      m.ingest(c,.5,efficiency);
      assertEquals(before+.5,c.mass()+m.reserve,1e-10);
      assertTrue(m.reserve<=4 && c.detritus>=0 && c.abiotic>=0);
    }
  }

  @Test void anAnimalCanRebuildPaidReservesBeforeBecomingHungryButStopsWhenSatisfied() {
    var m=new AnimalMetabolism();m.reserve=.1;
    assertTrue(m.feedingNeed(0)>.6);
    assertTrue(m.foodDemand(100,0,.8,.7)>1);
    m.reserve=AnimalMetabolism.FORAGING_RESERVE;
    assertEquals(0,m.feedingNeed(0));assertEquals(0,m.foodDemand(100,0,.8,.7));
    assertTrue(m.foodDemand(100,.5,.8,.7)<1);
  }

  @Test void fractionalMoodLossIsIndependentOfUpdateBatching() {
    var fine=new WellbeingProgress();var coarse=new WellbeingProgress();
    double a=fine.sample(.2,.9,.7,0,.8),b=coarse.sample(.2,.9,.7,0,.8);
    for(int n=0;n<1000;n++)a=fine.sample(.2,.9,a-.00003,0,.8);
    for(int n=0;n<50;n++)b=coarse.sample(.2,.9,b-.0006,0,.8);
    assertEquals(.67,a,1e-10);assertEquals(a,b,1e-10);
    assertTrue(fine.comfort(.7,.1,.9,.8,20,5600)>.69);
  }

  @Test void aRealMealHasVisibleWellbeingFeedbackAndCannotRewardItself() {
    var w=new WellbeingProgress();int p=w.sample(900,900,500,0,.8);
    p=w.sample(400,900,p,0,.8);assertEquals(600,p);
    for(int i=0;i<100;i++)p=w.sample(400,900,p,0,.8);
    assertEquals(600,p);
  }

  @Test void aSmallMatureAlgaCanFundItsOwnVegetativePropagule() {
    var store=new BiologyStore(new UUID(794,1));var o=store.spawn(0,SessileOrganism.Kind.MACROALGAE);
    o.biomass=.9;o.spaceCapacity=1;o.age=6000;
    var c=MacroalgaeNight076Test.water();o.advance(c,20,0,.7,1,14./42,3);
    assertTrue(o.recruitmentPrepared(),"Small occupied plot cannot require four units of adult tissue");
    o.reproductionProgress=6000;double before=o.biomass;
    var p=store.release(o,0,.5,1.3,.5,0);
    assertNotNull(p);assertEquals(.125,p.mass,1e-12);
    assertEquals(before,o.biomass+p.mass,1e-12);assertTrue(o.biomass>=.5);
  }

  @Test void obstructedPlotsMoveFrondsWithoutDeletingAnyOrganismOrMass() {
    var plants=new ArrayList<SessileOrganism>();
    for(int n=0;n<3;n++) {var o=new SessileOrganism(new UUID(794,n),n,0,n,SessileOrganism.Kind.MACROALGAE);
      o.support=1;o.biomass=3;o.blockedSurfaceMask=0x33;plants.add(o);}
    AlgalSurfaceLayout.allocate(plants);int taken=0;
    for(var o:plants){assertEquals(0,o.surfaceMask&0x33);assertEquals(0,taken&o.surfaceMask);taken|=o.surfaceMask;}
    assertEquals(9,plants.stream().mapToDouble(o->o.biomass).sum());
    for(var o:plants)o.blockedSurfaceMask=0;
    AlgalSurfaceLayout.allocate(plants);assertEquals(3,plants.size());
  }

  @Test void croppedFrondsNeverSwayOutsideTheirOwnQuarterPlotOnAnyFace() {
    for(var face:net.minecraft.core.Direction.values())for(int site=0;site<16;site++) {
      var o=new BiologyNetwork.Individual(new UUID(794,site),(byte)0,794,0,0,0,(byte)face.ordinal(),1,1,(byte)0,1,(byte)0,1<<site);
      var box=AlgalSurfaceLayout.plot(0,0,0,face.ordinal(),site,1).inflate(.0011);
      AlgalGeometry.emit(o,(g,c,t,m,xyz,uv)->{
        for(int time=0;time<240;time+=7)for(int v=0;v<4;v++) {
          var p=BiologyMotion.position(xyz[v*3],xyz[v*3+1],xyz[v*3+2],m,time);
          assertTrue(p[0]>=box.minX && p[0]<=box.maxX && p[1]>=box.minY && p[1]<=box.maxY
              && p[2]>=box.minZ && p[2]<=box.maxZ,"Frond outside its reserved plot "+face+" point="+Arrays.toString(p)+" box="+box);
        }
      });
    }
  }
}
