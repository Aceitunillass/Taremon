package com.taremon.shores.test;

import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.entity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_coastal0797_qa")
@PrefixGameTestTemplate(false)
public final class CoastalRecovery0797GameTests {
  static void corridor(GameTestHelper h, boolean wet) {
    var a=Reef327GameTests.arena(h);
    for(var morph:new ShoreMorph[]{ShoreMorph.CHONKY_SHRIMP,ShoreMorph.MANTIS_SHRIMP,ShoreMorph.CRAYFISH,ShoreMorph.PRAWN}) {
      int width=morph==ShoreMorph.CRAYFISH?2:1;
      for(int x=-1;x<=width;x++)for(int z=-4;z<=4;z++)for(int y=0;y<3;y++)
        h.getLevel().setBlock(a.pos.offset(x,y,z),
            x==-1||x==width?Blocks.STONE.defaultBlockState():
                wet?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
      var c=Coordinated019GameTests.creature(h,a,morph,new Vec3(a.pos.getX()+width/2.,a.pos.getY()+.01,a.pos.getZ()+2.5));
      c.setNoAi(false); c.tickCount=2; c.baseTick(); c.setYRot(0);
      c.setOnGround(true);c.setState("EXPLORE","walk","Movement regression fixture");
      var goal=c.position().add(0,0,-4);
      Reef327GameTests.field(c,"directPursuit",goal);
      double start=c.getZ();
      for(int i=0;i<30;i++) {
        c.getMoveControl().setWantedPosition(goal.x,goal.y,goal.z,1);
        c.getMoveControl().tick();
        c.travel(new Vec3(c.xxa,c.yya,c.zza));
        h.assertTrue(h.getLevel().noCollision(c,c.getBoundingBox()),"No penetration: "+morph);
      }
      h.assertTrue(c.getZ()<start-.05,"Route remains reachable when rotation is blocked: "+morph+" moved="+(c.getZ()-start));
      c.discard();
    }
    Reef327GameTests.done(h,a);
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void fourShrimpMorphsCanBackOutOfWetNarrowCorridors(GameTestHelper h){corridor(h,true);}
  @GameTest(template="empty",timeoutTicks=30)
  public static void fourShrimpMorphsCanBackOutOfDryNarrowCorridors(GameTestHelper h){corridor(h,false);}

  @GameTest(template="empty",timeoutTicks=30)
  public static void exactFloorSupportDoesNotRequireLookingAnExtraBlockDown(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.MANTIS_SHRIMP,
        new Vec3(a.pos.getX()+.5,a.pos.getY()+.01,a.pos.getZ()+.5));
    var found=OrganismPhysics.floorPoint(c,c.position(),0);
    h.assertTrue(found.isPresent()&&Math.abs(found.get().y-a.pos.getY())<1e-8,"Exact native support found with zero downward search");
    h.assertTrue(OrganismPhysics.floorPoint(c,c.position().add(0,.4,0),0).isEmpty(),"Cannot invent a floor beyond the query");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=30)
  public static void purelyVerticalSwimmingDoesNotCreateHorizontalThrust(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.PRAWN,Coordinated019GameTests.center(a).add(0,.4,0));
    c.setNoAi(false);c.tickCount=2;c.baseTick();c.setState("SWIM","swim","Vertical fixture");
    var goal=c.position().add(0,1,0);Reef327GameTests.field(c,"directPursuit",goal);
    c.getMoveControl().setWantedPosition(goal.x,goal.y,goal.z,1);c.getMoveControl().tick();
    h.assertTrue(c.zza==0&&c.xxa==0,"No phantom forward stroke on vertical route");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=30)
  public static void musselCannotKeepCementingAfterLeavingItsSupport(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.MUSSEL,Coordinated019GameTests.center(a).add(0,2,0));
    Reef327GameTests.field(c,"attachmentSince",100L);Reef327GameTests.field(c,"finalAttachment",true);
    Reef327GameTests.field(c,"substrateValid",true);
    Reef327GameTests.call(c,"senseOpportunities",new Class[]{EcosystemData.Anchor.class,long.class},a,2000L);
    h.assertTrue((long)Prerelease01GameTests.get(c,"attachmentSince")==0L,"Residence resets when unsupported");
    h.assertTrue(!(boolean)Prerelease01GameTests.get(c,"finalAttachment"),"Detached byssal attachment is released");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=30)
  public static void mantisReachesItsChamberBeforeLayingExactlyOnePaidClutch(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.MANTIS_SHRIMP,Coordinated019GameTests.center(a));
    var chamber=a.pos.below(2);
    for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++) {
      h.getLevel().setBlock(chamber.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
      for(int y=0;y<2;y++)h.getLevel().setBlock(chamber.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);
    }
    var tag=new CompoundTag();var b=new CompoundTag();b.putLong("Chamber",chamber.asLong());b.putInt("Excavated",18);tag.put("ShrimpBurrow",b);c.shrimpBurrow.load(tag);
    c.reproduction.fertilized=true;c.reproduction.gestation=600;c.reproduction.reservedMass=2;c.reproduction.donor=c.genetics.genome();
    h.assertTrue(c.shrimpBurrow.decide(c,a,2000),"Brood approach is selected");
    h.assertTrue(c.reproduction.fertilized&&!c.state().equals("LAY_WAIT"),"Laying cannot cancel the approach");
    c.setPos(c.shrimpBurrow.site());
    h.assertTrue(c.shrimpBurrow.decide(c,a,2020),"Reached chamber");
    var brood=c.reproduction.brood;
    h.assertTrue(!c.reproduction.fertilized&&brood!=null,"Actual paid clutch is deposited");
    c.shrimpBurrow.decide(c,a,2040);
    h.assertTrue(brood.equals(c.reproduction.brood),"No second clutch or duplicated reproductive mass");
    Reef327GameTests.done(h,a);
  }

  static void contactMealContext(GameTestHelper h,boolean pause) {
    var a=Reef327GameTests.arena(h);a.simulationRate(2);StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.SEA_SLUG,Coordinated019GameTests.center(a));
    c.hunger=1000;c.energy=900;c.reproduction.fertilized=true;c.metabolism.reserve=0;
    var local=Reef327GameTests.cell(h,a,c);
    var cn=com.taremon.shores.ShoreContent.CNIDARIAN.get().create(h.getLevel());cn.setPos(c.position().add(.7,0,0));cn.initialize(a,CnidarianMorph.ANEMONE,true);
    cn.attachment().substrate(a.pos.below().asLong());h.getLevel().addFreshEntity(cn);local.known=false;
    var spatial=a.spatial(h.getLevel());Reef327GameTests.field(spatial,"budgetTick",h.getLevel().getGameTime());Reef327GameTests.field(spatial,"scansThisTick",Integer.MAX_VALUE);
    if(pause)a.simulationRate(0);
    double body=cn.cycle.body,total=local.mass()+body+c.metabolism.reserve;
    Reef327GameTests.call(c,"utilityAct",new Class[]{EcosystemData.Anchor.class,long.class},a,100L);
    h.assertTrue(!a.biology.cells().containsKey(Long.MIN_VALUE),"No ghost allocation");
    if(pause)h.assertTrue(cn.cycle.body==body,"Paused action must not debit prey");
    else{h.assertTrue(cn.cycle.body<body&&c.metabolism.reserve>0,"Contact food works without habitat telemetry");h.assertTrue(Math.abs(total-local.mass()-cn.cycle.body-c.metabolism.reserve)<1e-9,"Meal conserves local mass");}
    cn.discard();Reef327GameTests.done(h,a);
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void actualPreyDigestionDoesNotWaitForHabitatTelemetry(GameTestHelper h){contactMealContext(h,false);}
  @GameTest(template="empty",timeoutTicks=30)
  public static void pauseCannotDebitPrey(GameTestHelper h){contactMealContext(h,true);}

  static BlockPos sedimentColumn(GameTestHelper h,EcosystemData.Anchor a) {
    var egg=a.pos.below(3);
    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<=2;y++)h.getLevel().setBlock(egg.offset(x,y,z),Blocks.SAND.defaultBlockState(),2);
    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=3;y<=4;y++)h.getLevel().setBlock(egg.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);
    return egg;
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void buriedClutchFindsWaterThroughThreeSedimentBlocks(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var egg=sedimentColumn(h,a);
    var out=BuriedHatching.waterOutlet(h.getLevel(),a,egg);
    h.assertTrue(egg.above(3).equals(out),"Real bounded water outlet");
    h.getLevel().setBlock(egg.above(),Blocks.STONE.defaultBlockState(),2);
    h.assertTrue(BuriedHatching.waterOutlet(h.getLevel(),a,egg)==null,"Cannot tunnel through a rock cap");
    Reef327GameTests.done(h,a);
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void shrimpHatchesOutsideSedimentWithoutLosingTheBroodWhenBlocked(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var egg=sedimentColumn(h,a);
    var genome=com.taremon.anchorlib.biology.genetics.Genome17.baseline();
    var brood=new BroodRecord(java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),null,BroodRecord.Kind.CHONKY,genome,genome,1,.1,false);brood.retainMorph(ShoreMorph.MANTIS_SHRIMP);
    var birth=new BroodRecord.Birth(0,java.util.UUID.randomUUID(),ShoreMorph.MANTIS_SHRIMP,genome,true,.1);
    h.getLevel().setBlock(egg.above(),Blocks.STONE.defaultBlockState(),2);
    h.assertTrue(!AnimalBirth.spawn(h.getLevel(),a,brood,birth,egg.getX()+.5,egg.getY()+.5,egg.getZ()+.5),"Blocked emergence defers birth");
    h.assertTrue(brood.consumed==0&&brood.mass==.1,"Failed placement cannot consume an egg");
    h.getLevel().setBlock(egg.above(),Blocks.SAND.defaultBlockState(),2);
    h.assertTrue(AnimalBirth.spawn(h.getLevel(),a,brood,birth,egg.getX()+.5,egg.getY()+.5,egg.getZ()+.5),"Actual live birth above sediment");
    var child=h.getLevel().getEntity(birth.id());h.assertTrue(child!=null&&h.getLevel().noCollision(child,child.getBoundingBox()),"Native baby collision clears sediment");
    h.assertTrue(brood.consumed==1&&brood.mass==0,"One paid egg, one newborn");Reef327GameTests.done(h,a);
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void removedCarrionCannotBeEatenAgain(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var corpse=com.taremon.shores.ShoreContent.CARCASS.get().create(h.getLevel());corpse.setPos(Coordinated019GameTests.center(a));
    corpse.initialize(a.id,java.util.UUID.randomUUID(),ShoreMorph.CHONKY_SHRIMP,1);h.getLevel().addFreshEntity(corpse);corpse.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
    h.assertTrue(corpse.consume(.1)==0,"Stale prey reference cannot pay a second meal");Reef327GameTests.done(h,a);
  }
}
