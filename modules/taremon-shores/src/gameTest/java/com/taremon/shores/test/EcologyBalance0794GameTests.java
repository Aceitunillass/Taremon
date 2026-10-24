package com.taremon.shores.test;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_save6_qa")
@PrefixGameTestTemplate(false)
public final class EcologyBalance0794GameTests {
  @GameTest(template="empty",timeoutTicks=50)
  public static void aPaidPropaguleActuallyReachesAndSettlesAFreePlotAtNight(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);TerrainFixture.ready(h.getLevel(),a);
    var grid=a.grid(h.getLevel().dimension().location().toString());
    long key=grid.cellAt(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);
    var spatial=a.spatial(h.getLevel());var in=spatial.request(key);
    var support=in.supports.stream().filter(s->s.block()==a.pos.below().asLong() && s.face()==Direction.UP.ordinal()).findFirst().orElseThrow();
    var env=new com.taremon.anchorlib.environmentmodule.field.MarineEnvironment(grid,
        new com.taremon.anchorlib.environmentmodule.field.CellSampler(){
          public boolean loaded(long k){return true;}
          public long worldTick(){return h.getLevel().getGameTime();}
          public boolean raining(){return false;}
          public boolean solarActive(){return true;}
          public double solarOutput(){return 0;}
          public double surface(long k){return a.pos.getY()+4;}
          public com.taremon.anchorlib.environmentmodule.field.CellSources scan(long k){
            return new com.taremon.anchorlib.environmentmodule.field.CellSources(1,0,0,1,true,0);
          }
        });
    env.debugBudget();env.cell(key);env.depth(key,true);
    Reef327GameTests.field(a,"environment",env);
    var c=a.biology.cell(key);c.known=c.aquatic=c.oxygenKnown=true;
    c.salinity=.5;c.oxygen=.9;c.abiotic=20;
    var parent=spatial.spawn(key,SessileOrganism.Kind.MACROALGAE,support,AlgalMorph.ULVA);
    h.assertTrue(parent!=null,"Parent uses actual rock support");
    parent.biomass=6;parent.maturity=1;parent.reproductionProgress=6000;
    AlgalSurfaceLayout.allocate(a.biology.at(key));
    var p=a.biology.release(parent,key,support.x(),support.y()+.8,support.z(),0);
    h.assertTrue(p!=null,"Actual paid release");double total=parent.biomass+p.mass;
    p.age=200;p.goal=true;p.goalCell=key;p.support=support.block();p.target=support.target();
    p.face=support.face();p.gx=support.x();p.gy=support.y();p.gz=support.z();
    a.clock.restore(2,6000);p.lastUnits=a.clock.units();
    var cycle=new SessileReproduction(a,spatial,grid,h.getLevel());
    for(int tick=0;tick<220 && !a.biology.propaguleSnapshot().isEmpty();tick++) {
      a.clock.advance(h.getLevel().getGameTime()+tick+1,true);cycle.tick();
    }
    h.assertTrue(a.biology.propaguleSnapshot().isEmpty() && a.biology.at(key).size()==2,
        "A physically reached free plot must become a colony at night");
    h.assertTrue(Math.abs(total-a.biology.at(key).stream().mapToDouble(o->o.biomass).sum())<1e-9,
        "Settlement transfers the original living mass without duplication or hidden feeding");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=50)
  public static void aPaidPlantMealUsesTheSameNutritionUnitsAsPaidAnimalTissue(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var snail=Coordinated019GameTests.creature(h,a,ShoreMorph.TURBAN_SNAIL,Coordinated019GameTests.center(a));
    TerrainFixture.ready(h.getLevel(),a);var c=Reef327GameTests.cell(h,a,snail);
    long key=a.grid(h.getLevel().dimension().location().toString()).cellAt(snail.getX(),snail.getY(),snail.getZ());
    var algae=a.biology.spawn(key,SessileOrganism.Kind.MACROALGAE);algae.biomass=4;
    snail.hunger=900;snail.energy=900;double before=algae.biomass;
    a.simulationRate(2);StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    h.assertTrue(!a.paused(),"A prepared running Anchor permits real feeding");
    double paid=snail.consumeLocalBiomass(1.2);
    h.assertTrue(paid>0 && Math.abs(before-algae.biomass-paid)<1e-9,"Actual finite algae are grazed");
    h.assertTrue(900-snail.hunger >= paid*790-1,"Plant meals cannot require eight times the biomass for the same satiation");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=50)
  public static void anAttachedReefAndAlgaeShareASupportWithoutOverlappingTheirPlots(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);TerrainFixture.ready(h.getLevel(),a);
    long key=a.grid(h.getLevel().dimension().location().toString()).cellAt(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);
    var in=a.spatial(h.getLevel()).request(key);
    var support=in.supports.stream().filter(s->s.block()==a.pos.below().asLong() && s.face()==Direction.UP.ordinal()).findFirst().orElseThrow();
    var algae=a.spatial(h.getLevel()).spawn(key,SessileOrganism.Kind.MACROALGAE,support,AlgalMorph.ULVA);
    h.assertTrue(algae!=null,"Algae begin on real rock");algae.biomass=16;AlgalSurfaceLayout.allocate(a.biology.at(key));
    var reef=Reef327GameTests.reef(h,a);
    AlgalSurfaceLayout.refresh(h.getLevel(),a,a.biology.at(key));
    h.assertTrue(reef.settled() && algae.surfaceMask!=0,"Both organisms retain an actual visible location");
    h.assertTrue(Integer.bitCount(algae.surfaceMask)<16,"The attached body reserves some quarter plots: blocked="+algae.blockedSurfaceMask+" body="+reef.getBoundingBox());
    h.assertTrue((algae.surfaceMask & algae.blockedSurfaceMask)==0 && algae.biomass==16,
        "Flexible fronds move out of physical flesh without culling or losing organic mass");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=50)
  public static void geometricDaylightCanPermitSettlementAtNightWithoutNightPhotosynthesis(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var sampler=new com.taremon.anchorlib.environmentmodule.field.CellSampler(){
      public boolean loaded(long k){return true;}
      public long worldTick(){return h.getLevel().getGameTime();}
      public boolean raining(){return false;}
      public boolean solarActive(){return true;}
      public double solarOutput(){return 0;}
      public double surface(long k){return a.pos.getY()+4;}
      public com.taremon.anchorlib.environmentmodule.field.CellSources scan(long k){
        return new com.taremon.anchorlib.environmentmodule.field.CellSources(1,0,0,1,true,0);
      }
    };
    var env=new com.taremon.anchorlib.environmentmodule.field.MarineEnvironment(a.grid(h.getLevel().dimension().location().toString()),sampler);
    env.debugBudget();env.cell(0);
    h.assertTrue(env.cachedLight(0).available() && env.cachedLight(0).value()==0,"Actual night illumination remains zero");
    h.assertTrue(env.cachedDaylightPotential(0).available() && env.cachedDaylightPotential(0).value()>0,
        "A physically lit water column remains a viable destination during the night");
    var o=a.biology.spawn(0,SessileOrganism.Kind.MACROALGAE);var c=a.biology.cell(0);
    c.known=c.aquatic=c.oxygenKnown=true;c.oxygen=.9;c.salinity=.5;c.abiotic=20;
    o.advance(c,100,0,env.cachedLight(0).value(),1,14./42,3);
    h.assertTrue(o.producerFlux.growth==0,"Potential daylight must never be fed into actual night photosynthesis");
    Reef327GameTests.done(h,a);
  }
}
