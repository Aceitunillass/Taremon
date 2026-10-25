package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_save6_qa")
@PrefixGameTestTemplate(false)
public final class ReportedBehaviorRegressionGameTests {
  @GameTest(template="empty", timeoutTicks=50)
  public static void mobileAnemoneMustReachShellBeforeAttachment(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var l=h.getLevel();
    var shell=ShoreContent.SHELL.get().create(l);
    shell.kind("mollusk_shell");shell.step(shell.total());shell.setNoGravity(true);
    shell.setPos(a.pos.getX()+.5,a.pos.getY()+.2,a.pos.getZ()+.5);
    l.addFreshEntity(shell);
    var body=ShoreContent.CNIDARIAN.get().create(l);
    body.setPos(shell.position().add(1.5,0,0));
    body.initialize(a,CnidarianMorph.ANEMONE,false);
    body.cycle.mode=ModularFeeding.LifeMode.POLYP;
    body.attachment().detach();l.addFreshEntity(body);
    h.assertTrue(body.mobile(),"Detached adult polyp can actually relocate");
    h.assertTrue(CnidarianShellGrowth.first(l,shell,body)==null,
        "A visible shell at 1.5 blocks cannot teleport a moving adult into attachment");
    var socket=ShellCnidarianSurface.exposed(shell).stream().filter(v->v.normal().y>.7).findFirst().orElseThrow();
    shell.setYRot(90);body.setPos(ShellCnidarianSurface.worldPoint(shell,socket));
    h.assertTrue(CnidarianShellGrowth.first(l,shell,body)!=null,"Actual contact remains attachable");
    h.assertTrue(CnidarianShellGrowth.attach(body,l,shell,socket),"Contact commits the same real shell socket");
    shell.discard();body.discard();Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", timeoutTicks=50)
  public static void reefFilteringAccountsForTheWholeHandlingInterval(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var reef=Reef327GameTests.reef(h,a);
    var cell=Reef327GameTests.cell(h,a,reef);cell.zoo=5;
    Reef327GameTests.field(reef,"action","FEED");
    Reef327GameTests.field(reef,"hunger",1.0);
    Reef327GameTests.field(reef,"handling",0.0);
    for(int i=0;i<4;i++)Reef327GameTests.call(reef,"executeBody",new Class<?>[]{EcosystemData.Anchor.class,double.class},a,10.0);
    double partitioned=5-cell.zoo;
    cell.zoo=5;Reef327GameTests.field(reef,"handling",0.0);
    Reef327GameTests.call(reef,"executeBody",new Class<?>[]{EcosystemData.Anchor.class,double.class},a,40.0);
    double single=5-cell.zoo;
    h.assertTrue(single>0 && Math.abs(single-partitioned)<1e-10,
        "Same 40 feeding ticks must consume the same finite food; split="+partitioned+" single="+single);
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", timeoutTicks=160)
  public static void foragerFishActuallyMovesAfterAttackInRunningAnchor(GameTestHelper h) {
    var a=Movement019GameTests.arena(h);
    var e=Movement019GameTests.fauna(h,a,FaunaMorph.FORAGER_FISH,Vec3.atBottomCenterOf(a.pos).add(0,1,0));
    Movement019GameTests.resume(h,a);
    final boolean[] attacked={false};final int[] attackTick={0};final Vec3[] start={e.position()};
    h.onEachTick(()->{
      if(!attacked[0] && e.tickCount>=8) {
        start[0]=e.position();attackTick[0]=e.tickCount;
        SurvivalMovementGameTests.attack(h,e);attacked[0]=true;
        h.assertTrue(e.biologicalAction().equals("FLEE"),"Real damage interrupts the current goal immediately: "+e.inspectFields());
      }
      if(attacked[0] && e.tickCount-attackTick[0]>=8) {
        h.assertTrue(e.isAlive() && e.position().distanceTo(start[0])>.06,
            "Attack must produce real travel within eight entity ticks: "+e.inspectFields());
        Movement019GameTests.done(h,a);
      }
    });
  }
  @GameTest(template="empty",timeoutTicks=50)
  public static void anOldPaidAlgalSporeCanAttachBeforeAdultHabitatBecomesSuitable(GameTestHelper h) {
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
    c.salinity=0;c.oxygen=.9;c.abiotic=20;
    var parent=spatial.spawn(key,SessileOrganism.Kind.MACROALGAE,support,AlgalMorph.FUCUS);
    h.assertTrue(parent!=null,"Parent uses actual rock support");
    parent.biomass=6;parent.maturity=1;parent.reproductionProgress=6000;
    AlgalSurfaceLayout.allocate(a.biology.at(key));
    var p=a.biology.release(parent,key,support.x(),support.y()+.8,support.z(),0);
    h.assertTrue(p!=null,"Actual paid release");double total=parent.biomass+p.mass;
    p.age=BiologyRates.get("propagule_lifespan")+100;p.goal=true;p.goalCell=key;p.support=support.block();p.target=support.target();
    p.face=support.face();p.gx=support.x();p.gy=support.y();p.gz=support.z();
    a.clock.restore(2,6000);p.lastUnits=a.clock.units();
    var cycle=new SessileReproduction(a,spatial,grid,h.getLevel());
    for(int tick=0;tick<220 && !a.biology.propaguleSnapshot().isEmpty();tick++) {
      a.clock.advance(h.getLevel().getGameTime()+tick+1,true);cycle.tick();
    }
    h.assertTrue(a.biology.propaguleSnapshot().isEmpty() && a.biology.at(key).size()==2,
        "A physically reached free plot must become a colony despite zero adult salinity suitability and an old larval age");
    h.assertTrue(Math.abs(total-a.biology.at(key).stream().mapToDouble(o->o.biomass).sum())<1e-9,
        "Settlement transfers the original living mass without duplication or hidden feeding");
    Reef327GameTests.done(h,a);
  }

}
