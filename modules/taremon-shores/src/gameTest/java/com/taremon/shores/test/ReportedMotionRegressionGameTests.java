package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_save6_qa")
@PrefixGameTestTemplate(false)
public final class ReportedMotionRegressionGameTests {
  private static ModularBody anemone(GameTestHelper h,EcosystemData.Anchor a) {
    var e=ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos(a.pos.getX()+.5,a.pos.getY()+.002,a.pos.getZ()+.5);
    e.initialize(a,CnidarianMorph.ANEMONE,true);
    e.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(e);return e;
  }

  @GameTest(template="empty",timeoutTicks=50)
  public static void overlappingAnemoneRecoversByPhysicalStepsAndThenAttaches(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);TerrainFixture.ready(h.getLevel(),a);
    var l=h.getLevel();var first=anemone(h,a);var e=anemone(h,a);
    var cell=Reef327GameTests.cell(h,a,e);cell.salinity=.65;cell.zoo=100;
    a.environment(l).debugBudget();a.environment(l).cell(0);a.environment(l).depth(0,true);
    var origin=e.position();var id=e.getUUID();var genome=e.genetics.genome();
    double mass=e.cycle.mass();int nodes=e.cycle.colony.nodes.size();
    h.assertTrue(!CnidarianSpace.freeEntity(l,e),"The fixture starts with a genuine overlap");
    CnidarianSpace.repair(l,e,a);
    h.assertTrue(e.position().equals(origin) && e.mobile() && e.cycle.movementTarget!=null,
        "Recovery selects a route without moving the body even one pixel");
    h.assertTrue(e.cycle.mass()==mass,"Selecting recovery cannot change paid biomass");
    double maxStep=0;int steps=0;
    for(;steps<250 && e.mobile();steps++) {
      if(steps%20==0){ExecutionFixture.advance(e,20);e.cycle.tick(e,l,a,20);}
      var before=e.position();
      Reef327GameTests.call(e,"steer",new Class<?>[]{net.minecraft.server.level.ServerLevel.class,EcosystemData.Anchor.class},l,a);
      maxStep=Math.max(maxStep,e.position().distanceTo(before));
      h.assertTrue(e.position().distanceTo(before)<.10,"Physical tick cannot teleport to a neighboring block");
    }
    h.assertTrue(!e.mobile() && CnidarianSpace.freeEntity(l,e),
        "Recovery must finish on an actually free support: steps="+steps+" pos="+e.position()+" action="+e.biologicalAction()+" target="+e.cycle.movementTarget);
    h.assertTrue(e.getUUID().equals(id) && e.genetics.genome().equals(genome)
        && e.cycle.colony.nodes.size()==nodes,"Identity, genome and the living colony survive recovery");
    System.out.println("REPORTS2_ANEMONE steps="+steps+" maxPhysicalStep="+maxStep+" displacement="+e.position().distanceTo(origin));
    first.discard();e.discard();Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=180)
  public static void foragerAttackMovesAtEveryMaintenancePhase(GameTestHelper h) {
    var starts=new java.util.LinkedHashMap<MetabolicBody,Vec3>();
    var arenas=new java.util.ArrayList<EcosystemData.Anchor>();
    for(int phase=0;phase<20;phase++) {
      var a=Movement019GameTests.arena(h);arenas.add(a);
      var e=ShoreContent.FAUNA.get(FaunaMorph.FORAGER_FISH).get().create(h.getLevel());
      e.setUUID(new java.util.UUID(0x0820000000000000L,0x820000L^phase));
      e.ecosystemId=a.id;e.geneticState().set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
      e.setPos(Vec3.atBottomCenterOf(a.pos).add(0,1,0));h.getLevel().addFreshEntity(e);a.participants.register(e);
      Movement019GameTests.resume(h,a);starts.put(e,e.position());
      SurvivalMovementGameTests.attack(h,e);
      h.assertTrue(e.biologicalAction().equals("FLEE"),"Immediate real attack response phase="+phase+" "+e.inspectFields());
    }
    var checked=new java.util.HashSet<MetabolicBody>();
    h.onEachTick(()->{
      for(var row:starts.entrySet()) {
        var e=row.getKey();if(checked.contains(e)||e.tickCount<8)continue;
        h.assertTrue(e.position().distanceTo(row.getValue())>.06,
            "Forager must travel within eight actual entity updates: "+e.inspectFields());
        checked.add(e);
      }
      if(checked.size()==starts.size()) {
        System.out.println("REPORTS2_FORAGER_ATTACK_PHASES verified="+checked.size());
        for(var a:arenas)Movement019GameTests.done(h,a);
      }
    });
  }

  @GameTest(template="empty",timeoutTicks=50)
  public static void reefPaidBirthDoesNotDoubleChargeAndCanResumeFiltering(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var e=Reef327GameTests.reef(h,a);
    var c=Reef327GameTests.cell(h,a,e);c.salinity=.65;c.zoo=5;
    e.geneticState().set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    e.lifeHistoryState().sex(com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.Sex.FEMALE);
    e.metabolism.reserve=.02;
    Reef327GameTests.field(e,"hunger",.02);Reef327GameTests.field(e,"energy",.9);
    e.reproduction.reservedMass=.12;
    e.reproduction.fertilize(com.taremon.anchorlib.biology.genetics.Genome17.baseline(),new java.util.UUID(82,4),false);
    e.reproduction.gestation=600;
    double body=e.bodyMass();
    Reef327GameTests.call(e,"release",new Class<?>[]{EcosystemData.Anchor.class},a);
    var brood=h.getLevel().getEntity(e.reproduction.brood);
    h.assertTrue(e.isAlive() && e.bodyMass()==body && e.metabolism.reserve==.02,
        "Release transfers the already paid brood without charging or killing the parent again");
    h.assertTrue(brood instanceof EggClutchEntity clutch && Math.abs(clutch.brood.mass-.12)<1e-10,
        "The real released cohort receives exactly its paid reproductive mass");
    Reef327GameTests.call(e,"choose",new Class<?>[]{EcosystemData.Anchor.class},a);
    h.assertTrue(e.biologicalAction().equals("FEED"),
        "Low reserves after birth must permit actual local feeding even with low hunger: "+e.inspectFields());
    for(int i=0;i<8;i++)Reef327GameTests.call(e,"runBehavior",new Class<?>[]{EcosystemData.Anchor.class,double.class},a,40.0);
    h.assertTrue(e.isAlive() && c.zoo<5 && e.metabolism.reserve>.02,
        "The accepted feeding goal must consume finite plankton and restore reserves: "+e.inspectFields());
    System.out.println("REPORTS2_REEF_POST_BIRTH reserve="+e.metabolism.reserve+" paidFood="+(5-c.zoo));
    Reef327GameTests.done(h,a);
  }
}
