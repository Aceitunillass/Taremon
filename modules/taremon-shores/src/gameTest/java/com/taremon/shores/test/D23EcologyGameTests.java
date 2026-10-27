package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.overlay.ScalarMetric;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_shores") @PrefixGameTestTemplate(false)
public final class D23EcologyGameTests {
 private static EcosystemData.Anchor arena(GameTestHelper h){var p=h.absolutePos(new BlockPos(32,20,32));var a=EcosystemData.get(h.getLevel()).add(p,com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);h.assertTrue(a!=null,"Independent anchor");a.simulationRate(0);return a;}
 private static void pool(GameTestHelper h,BlockPos center,int depth){for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){h.getLevel().setBlock(center.offset(x,-depth,z),Blocks.STONE.defaultBlockState(),2);for(int y=1-depth;y<=0;y++)h.getLevel().setBlock(center.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);h.getLevel().setBlock(center.offset(x,1,z),Blocks.AIR.defaultBlockState(),2);}}
 private static void done(GameTestHelper h,EcosystemData.Anchor a){EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);h.succeed();}
 @GameTest(template="empty",timeoutTicks=30) public static void realWaterSamplingSeparatesShallowAndDeepOxygen(GameTestHelper h){
  var a=arena(h);pool(h,a.pos,1);pool(h,a.pos.east(6),12);long deep=CellKey3D.pack(2,0,0);
  var env=a.environment(h.getLevel());var shallowProfile=env.waterBody(0);var deepProfile=env.waterBody(deep);
  h.assertTrue(shallowProfile.available()&&deepProfile.available(),"Both source-water surfaces resolved");
  h.assertTrue(shallowProfile.meanDepth()==1&&deepProfile.meanDepth()==12,"Volume supports distinguish equal top surfaces");
  var spatial=a.spatial(h.getLevel());spatial.request(0);spatial.request(deep);var shallow=a.biology.cell(0);var bottom=a.biology.cell(deep);shallow.oxygen=bottom.oxygen=.1;
  OxygenEcology.atmosphere(shallow,100,shallowProfile,a.pos.getY()+.5,.5);OxygenEcology.atmosphere(bottom,100,deepProfile,a.pos.getY()+.5,.5);
  h.assertTrue(shallow.oxygen>bottom.oxygen&&shallow.oxygen<.2,"Gradual real shallow > deep basal oxygen");
  var metric=(ScalarMetric<ShoreOverlays.Context>)ShoreOverlays.REGISTRY.metric("oxygen");var value=metric.provider().sample(new ShoreOverlays.Context(h.getLevel(),a),0);
  h.assertTrue(value.available()&&value.value()==shallow.oxygen,"Actual generic CELL_SCALAR provider reads authoritative Oxygen");
  h.assertTrue(BiologyInspectionScalar(h,a)==shallow.oxygen,"Inspector reports the same scalar");done(h,a);
 }
 private static double BiologyInspectionScalar(GameTestHelper h,EcosystemData.Anchor a){var o=new com.google.gson.JsonObject();BiologyInspection.values(o,h.getLevel(),a,a.pos.getX()+.5,a.pos.getY()+.5,a.pos.getZ()+.5);return o.get("oxygen").getAsDouble();}
 @GameTest(template="empty",timeoutTicks=30) public static void realWaterEditInvalidatesConnectedSurfaceCache(GameTestHelper h){var a=arena(h);pool(h,a.pos,1);var env=a.environment(h.getLevel());double first=env.waterBody(0).surfaceY();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.pos.offset(x,1,z),Blocks.WATER.defaultBlockState(),2);h.assertTrue(env.waterBody(0).surfaceY()==first+1,"Block hook recomputes dominant connected surface");done(h,a);}
 @GameTest(template="empty",timeoutTicks=30) public static void animalDeathLeavesOnePaidPhysicalCarcass(GameTestHelper h){var a=arena(h);pool(h,a.pos,1);var animal=ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());animal.ecosystemId=a.id;animal.setPos(a.pos.getX()+.5,a.pos.getY(),a.pos.getZ()+.5);double paid=animal.bodyMass()+animal.metabolism.reserve;animal.die(animal.damageSources().generic());var corpses=h.getLevel().getEntitiesOfClass(com.taremon.shores.entity.CarcassEntity.class,animal.getBoundingBox().inflate(2));h.assertTrue(corpses.size()==1&&Math.abs(corpses.getFirst().mass()-paid)<1e-8&&a.biology.cell(0).detritus==0,"Death creates one finite physical food pool; no duplicate detritus");var nbt=animal.saveWithoutId(new CompoundTag());var copy=ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());copy.load(nbt);copy.die(copy.damageSources().generic());h.assertTrue(h.getLevel().getEntitiesOfClass(com.taremon.shores.entity.CarcassEntity.class,animal.getBoundingBox().inflate(2)).size()==1,"Saved death guard prevents duplicate carcass");var corpse=corpses.getFirst();double meal=corpse.consume(paid*.4);h.assertTrue(Math.abs(meal+corpse.mass()-paid)<1e-8&&a.biology.cell(0).detritus==0,"Physical consumption debits only the carcass");corpse.discard();h.assertTrue(Math.abs(a.biology.cell(0).detritus-(paid-meal))<1e-8,"Remaining organic matter returns once on carcass destruction");done(h,a);}
 @GameTest(template="empty",timeoutTicks=30) public static void basaltIsAWeakThermalSourceAndSlabsRemainUnchanged(GameTestHelper h){double basalt=ScalarSources.heat(Blocks.BASALT.defaultBlockState()),smooth=ScalarSources.heat(Blocks.SMOOTH_BASALT.defaultBlockState()),magma=ScalarSources.heat(Blocks.MAGMA_BLOCK.defaultBlockState());h.assertTrue(basalt>0&&smooth==basalt&&basalt<magma*.15,"Vanilla basalt is deliberately warm but weak");h.succeed();}
 @GameTest(template="empty",timeoutTicks=100) public static void oxygenPauseAndPhysiologyPersistWithoutNewScans(GameTestHelper h){var a=arena(h);pool(h,a.pos,1);a.spatial(h.getLevel()).request(0);var c=a.biology.cell(0);c.phyto=10;c.abiotic=30;c.oxygen=.23;var saved=c.save();h.runAfterDelay(40,()->{h.assertTrue(c.save().equals(saved),"Pause freezes authoritative oxygen, mass and physiology");var loaded=CellResources.load(c.save());h.assertTrue(loaded.save().equals(c.save()),"Resource v2 round trip exact");h.assertTrue(a.spatial(h.getLevel()).scansThisTick()<=BiologyRates.SCAN_BUDGET,"Fixed world-read budget during pause");done(h,a);});}
 @GameTest(template="empty",timeoutTicks=980) public static void realAnimalHypoxiaIsGradualAndPersistent(GameTestHelper h){
  var a=arena(h);pool(h,a.pos,1);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.pos.offset(x,1,z),Blocks.STONE.defaultBlockState(),2);
  for(int n=-2;n<=2;n++){h.getLevel().setBlock(a.pos.offset(-2,0,n),Blocks.STONE.defaultBlockState(),2);h.getLevel().setBlock(a.pos.offset(2,0,n),Blocks.STONE.defaultBlockState(),2);h.getLevel().setBlock(a.pos.offset(n,0,-2),Blocks.STONE.defaultBlockState(),2);h.getLevel().setBlock(a.pos.offset(n,0,2),Blocks.STONE.defaultBlockState(),2);}
  a.spatial(h.getLevel()).request(0);a.biology.cell(0).oxygen=.001;TerrainFixture.resume(h.getLevel(),a,2);
  var c=ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());c.ecosystemId=a.id;c.setPos(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);c.setNoAi(true);c.setNoGravity(true);c.hunger=0;h.getLevel().addFreshEntity(c);EcosystemData.get(h.getLevel()).register(c);
  h.runAfterDelay(80,()->{h.assertTrue(c.hypoxiaStress()>0&&c.energy<900&&c.getHealth()==c.getMaxHealth(),"Hypoxia first reduces physiology without instant damage");var copy=ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());copy.load(c.saveWithoutId(new CompoundTag()));h.assertTrue(copy.hypoxiaStress()==c.hypoxiaStress(),"Hypoxic exposure persists across NBT");
    // Continue the persistence check with a genuinely pre-exposed save near the
    // authored grace boundary. The fresh 80-tick phase above must cause no damage.
    var exposed=c.saveWithoutId(new CompoundTag());
    double grace=AnimalPhysiology.day(a)*AnimalPhysiology.of(c.morph().name()).anoxiaGraceDays()*c.genetics.profile().resilience();
    exposed.putDouble("HypoxiaStress",Math.max(c.hypoxiaStress(),grace-500));c.load(exposed);
  });
  h.runAfterDelay(920,()->{h.assertTrue(c.hypoxiaStress()>=600,"Sustained exposure: stress="+c.hypoxiaStress()+", oxygen="+a.biology.cell(0).oxygen+", inWater="+c.isInWater());h.assertTrue(c.getHealth()<c.getMaxHealth(),"Sustained severe hypoxia eventually damages a real animal after a complete 200-tick damage interval; stress="+c.hypoxiaStress());c.discard();done(h,a);});
 }
}

