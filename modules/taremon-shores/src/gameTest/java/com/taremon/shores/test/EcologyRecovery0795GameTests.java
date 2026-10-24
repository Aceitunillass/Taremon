package com.taremon.shores.test;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_ecology0795_qa")
@PrefixGameTestTemplate(false)
public final class EcologyRecovery0795GameTests {
  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=40)
  public static void aRayReachesAndActuallyEatsInsteadOfDetouringAroundItsOwnMeal(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var center = Coordinated019GameTests.center(a).add(0, .4, 0);
    var ray = Coordinated019GameTests.expansion(h, a, FaunaMorph.STINGRAY, center.add(0,0,-1));
    var prey = Coordinated019GameTests.creature(h, a, ShoreMorph.PRAWN, center.add(0,0,3));
    Feeding019GameTests.warm(h,a,ray);
    Reef327GameTests.field(ray,"foodTarget",prey);
    Reef327GameTests.field(ray,"action","VENTRAL_FEED");
    Reef327GameTests.field(ray,"target",prey.getUUID().toString());
    double hunger=ray.hungerScore(), mass=prey.bodyMass();
    for(int n=0;n<500 && prey.isAlive();n++) {
      Reef327GameTests.field(ray,"age",100L+n);
      Reef327GameTests.call(ray,"execute",new Class[]{EcosystemData.Anchor.class,double.class},a,1.);
      Reef327GameTests.call(ray,"steer",new Class[]{double.class},1.);
    }
    h.assertTrue(prey.bodyMass()<mass && ray.hungerScore()<hunger,"Contact route must pay real prey tissue");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=30)
  public static void aShellBuilderCanPayForAPartialGrowthBatch(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var e=Coordinated019GameTests.creature(h,a,ShoreMorph.MUREX,Coordinated019GameTests.center(a));
    e.debugCreateShell();
    var c=Reef327GameTests.cell(h,a,e);
    var shell=e.shell();
    h.assertTrue(shell.nextGrowthFragments(1)>1,"Fixture requires a batch, unlike one-voxel snail cycles");
    c.abiotic=.002;
    int before=shell.step();
    h.assertTrue(shell.growWithMinerals(e,1),"Can buy one fragment");
    h.assertTrue(shell.step()==before+1 && Math.abs(c.abiotic)<1e-9,"Exactly one funded fragment");
    h.assertTrue(!shell.growWithMinerals(e,1),"No unpaid growth");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=30)
  public static void gullCanEatAnAccessibleSmallAquaticAnimalRegardlessOfItsBodyAdapter(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var bird=ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId=a.id;bird.setPos(Vec3.atBottomCenterOf(a.pos.above(6)));
    bird.hunger=950;bird.energy=900;h.getLevel().addFreshEntity(bird);
    var prey=Coordinated019GameTests.expansion(h,a,FaunaMorph.ZOOID_COPEPOD,bird.position().add(0,0,.6));
    prey.born(Genome17.baseline(),UUID.randomUUID(),UUID.randomUUID(),.02);
    h.assertTrue(bird.manageablePrey(prey)&&bird.surfacePrey(prey),"Accessible finite compatible tissue");
    Reef327GameTests.field(bird,"preyId",prey.getUUID());
    Reef327GameTests.field(bird,"age",200L);
    double mass=prey.bodyMass(), reserve=bird.metabolism.reserve;
    int hunger=bird.hunger;
    Reef327GameTests.call(bird,"hunt",new Class[]{net.minecraft.server.level.ServerLevel.class,EcosystemData.Anchor.class,boolean.class},h.getLevel(),a,false);
    h.assertTrue(prey.bodyMass()<mass && bird.metabolism.reserve>reserve && bird.hunger<=hunger,
        "Fractional bite must debit tissue and credit nutrition without requiring a whole hunger point");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=40)
  public static void aWhaleSearchDoesNotStarveOuterBreathingColumns(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    for(int x=-12;x<=13;x++)for(int z=-12;z<=12;z++) {
      for(int y=0;y<4;y++)h.getLevel().setBlock(a.pos.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);
      h.getLevel().setBlock(a.pos.offset(x,4,z),x>=7 && Math.abs(z)<=4?Blocks.AIR.defaultBlockState():Blocks.STONE.defaultBlockState(),2);
    }
    var whale=Coordinated019GameTests.whale(h,a,Vec3.atBottomCenterOf(a.pos).add(0,.5,0));
    Vec3 exit=null;
    for(int i=0;i<4 && exit==null;i++)exit=(Vec3)Reef327GameTests.call(whale,"findSurface",new Class[]{EcosystemData.Anchor.class},a);
    h.assertTrue(exit!=null && exit.x>a.pos.getX()+6,"Bounded scans must reach the outer opening: "+exit);
    h.assertTrue(h.getLevel().noCollision(whale,whale.getBoundingBox().move(exit.subtract(whale.position()))),"Real body clearance");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=30)
  public static void severeThirstPrioritizesARealDrinkingOpportunityWithoutOverridingFlightSafety(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var bird=ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId=a.id;bird.setPos(Vec3.atBottomCenterOf(a.pos.above(6)));h.getLevel().addFreshEntity(bird);
    bird.hydrationState().water=.1;
    var c=new NormalizedUtility.Candidate("DRINK","block:1",Genome17.Primary.RESOURCE,1,.95,.01,0,0,.02,0,true,"");
    h.assertTrue(LifeGoalRisk.adapt(c,bird).category().equals("IMMEDIATE_HYDRATION"),"Severe thirst priority");
    h.assertTrue(!LifeGoalRisk.adapt(c.gate(false,"Unavailable"),bird).allowed(),"Never bypass physical drinking gate");
    bird.hydrationState().water=.9;
    h.assertTrue(!LifeGoalRisk.adapt(c,bird).category().equals("IMMEDIATE_HYDRATION"),"No thirst crisis when hydrated");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=40)
  public static void lowHungerCannotHideDepletedReservesAcrossBenthicTailAndReefBodies(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    for(var morph:List.of(FaunaMorph.SEA_CUCUMBER,FaunaMorph.DEEP_SEA_CUCUMBER,FaunaMorph.SHORE_CRAB,FaunaMorph.SEAHORSE,FaunaMorph.REEF_ECHINODERM)) {
      var e=ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
      e.ecosystemId=a.id;e.setPos(Coordinated019GameTests.center(a));h.getLevel().addFreshEntity(e);a.participants.register(e);
      Feeding019GameTests.warm(h,a,e);
      Reef327GameTests.field(e,"hunger",.01);e.metabolism.reserve=0;
      Reef327GameTests.field(e,"sediment",1.);
      Reef327GameTests.call(e,"updateInWaterStateAndDoFluidPushing",new Class[]{});
      var c=Reef327GameTests.cell(h,a,e);c.detritus=c.zoo=c.phyto=2;
      @SuppressWarnings("unchecked")
      var candidates=(List<NormalizedUtility.Candidate>)Reef327GameTests.call(e,"bodyCandidates",new Class[]{EcosystemData.Anchor.class},a);
      h.assertTrue(candidates.stream().anyMatch(q->LifeGoalRisk.nutritionCandidate(q)&&q.urgency()>=.79),"Reserve feeding drive for "+morph);
      double before=c.mass()+e.metabolism.reserve;
      double paid=e.feedLocal(a,.1);
      h.assertTrue(paid>0 && e.metabolism.reserve>0,"Finite local food for "+morph);
      h.assertTrue(Math.abs(c.mass()+e.metabolism.reserve-before)<1e-8,"Resource ledger closes for "+morph);
      e.discard();
    }
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty", templateNamespace="taremon_save6_qa", timeoutTicks=40)
  public static void aBuriedHagfishCanEmergeForKnownLiveFoodAsWellAsCarrion(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var center=Coordinated019GameTests.center(a).add(0,.1,0);
    var hag=Coordinated019GameTests.expansion(h,a,FaunaMorph.HAGFISH,center);
    var food=Coordinated019GameTests.expansion(h,a,FaunaMorph.ZOOID_KRILL,center.add(0,1,0));
    Feeding019GameTests.warm(h,a,hag);
    for(int z=-2;z<=2;z++)h.getLevel().setBlock(a.pos.offset(0,0,z),Blocks.SAND.defaultBlockState(),2);
    Reef327GameTests.field(hag,"burrow",2);Reef327GameTests.field(hag,"foodTarget",food);
    h.assertTrue(hag.capabilities().has(Tag.BURROW),"Existing burrowing has a capability tag");
    Feeding019GameTests.choose(h,a,hag);
    h.assertTrue(hag.biologicalAction().equals("EMERGE"),"Known live meal can trigger emergence: "+hag.biologicalDecision().debug());
    Reef327GameTests.call(hag,"execute",new Class[]{EcosystemData.Anchor.class,double.class},a,1.);
    for(int i=0;i<100;i++)Reef327GameTests.call(hag,"steer",new Class[]{double.class},1.);
    h.assertTrue(((Number)Prerelease01GameTests.get(hag,"burrow")).intValue()==0,"Actual emergence completes");
    Reef327GameTests.done(h,a);
  }
}
