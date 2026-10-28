package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.inspection.ShoreDebug;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_beta_qa") @PrefixGameTestTemplate(false)
public final class BetaGameTests {
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=30)
 public static void actualSubstrateTagsOfThermalAndMineralRocks(GameTestHelper h){
  var l=h.getLevel();var pos=h.absolutePos(new BlockPos(32,20,32));var consolidated=com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CONSOLIDATED.bit;var rough=com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.ROUGH.bit;var porous=com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.POROUS.bit;
  var firm=com.taremon.shores.environment.PhysicalAffordances.FIRM;
  for(var block:java.util.List.of(com.taremon.shores.GeologicalContent.HYDROTHERMAL_VENT.get(),com.taremon.shores.GeologicalContent.SULFUROUS_STONE.get(),com.taremon.shores.GeologicalContent.ABYSSAL_STONE.get())){
   l.setBlock(pos,block.defaultBlockState(),3);h.assertTrue(com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(l.getBlockState(pos))==(consolidated|rough|(block==com.taremon.shores.GeologicalContent.ABYSSAL_STONE.get()?0:porous)),"Thermal stone exposes exact effective substrate tags, with compact abyssal stone not treated as porous: "+block);h.assertTrue(com.taremon.shores.environment.PhysicalAffordances.allows(l,pos,firm),"Previous thermal stone supports the existing firm attachment affordance");
  }
  h.assertTrue(com.taremon.shores.GeologicalContent.MINERAL_ROCKS.size()==11,"Seven geologically named mineralizations and their four clean host rocks");
  for(var entry:com.taremon.shores.GeologicalContent.MINERAL_ROCKS.entrySet()){
   var block=entry.getValue().get();l.setBlock(pos,block.defaultBlockState(),3);h.assertTrue(com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(l.getBlockState(pos))==(consolidated|rough|(entry.getKey().contains("limestone")?com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CALCAREOUS.bit:0)|(entry.getKey().endsWith("sandstone")?porous:0)),"Effective host-specific substrate mask: "+entry.getKey());h.assertTrue(com.taremon.shores.environment.PhysicalAffordances.allows(l,pos,firm),"Real fauna attachment affordance: "+entry.getKey());h.assertTrue(com.taremon.shores.ShoreCreativeTab.items().contains(block.asItem()),"Item visible in creative: "+entry.getKey());h.assertTrue(block.defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"Pickaxe tag loaded: "+entry.getKey());
  }
  l.removeBlock(pos,false);h.succeed();
 }
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=60)
 public static void hydrothermalBlocksHeatWithoutMagmaSuction(GameTestHelper h){
  var l=h.getLevel();var vent=com.taremon.shores.GeologicalContent.HYDROTHERMAL_VENT.get();var sulfur=com.taremon.shores.GeologicalContent.SULFUROUS_STONE.get();
  var abyssal=com.taremon.shores.GeologicalContent.ABYSSAL_STONE.get();h.assertTrue(com.taremon.anchorlib.environmentmodule.field.ScalarSources.heat(abyssal.defaultBlockState())==.12&&com.taremon.shores.ShoreCreativeTab.items().contains(abyssal.asItem()),"Abyssal stone is a real mild 0.12 heat source with a creative item");
  double magma=com.taremon.anchorlib.environmentmodule.field.ScalarSources.heat(Blocks.MAGMA_BLOCK.defaultBlockState());
  h.assertTrue(com.taremon.anchorlib.environmentmodule.field.ScalarSources.heat(vent.defaultBlockState())==magma,"Vent enters the existing thermal grid at exactly the magma intensity");
  h.assertTrue(com.taremon.anchorlib.environmentmodule.field.ScalarSources.heat(sulfur.defaultBlockState())==.35,"Sulfur stone uses its real datapack heat intensity");
  h.assertTrue(com.taremon.shores.ShoreCreativeTab.items().contains(vent.asItem())&&com.taremon.shores.ShoreCreativeTab.items().contains(sulfur.asItem()),"Both real block items are available in Shores creative tab");
  h.assertTrue(vent.getClass()!=Blocks.MAGMA_BLOCK.getClass(),"Vent has no inherited magma behavior");
  var p=h.absolutePos(new BlockPos(32,20,32));var control=p.offset(3,0,0);l.setBlock(p,vent.defaultBlockState(),3);l.setBlock(control,Blocks.MAGMA_BLOCK.defaultBlockState(),3);
  for(int y=1;y<=3;y++){l.setBlock(p.above(y),Blocks.WATER.defaultBlockState(),3);l.setBlock(control.above(y),Blocks.WATER.defaultBlockState(),3);}
  h.runAfterDelay(35,()->{h.assertTrue(l.getBlockState(p.above()).is(Blocks.WATER),"Vent keeps water ordinary after vanilla scheduled ticks: no suction column");h.assertTrue(l.getBlockState(control.above()).is(Blocks.BUBBLE_COLUMN),"Vanilla magma control actually creates its suction column");h.succeed();});
 }
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=40)
 public static void inspectorWeatherActionsReachTheActualAnchorSolarState(GameTestHelper h){
  var level=h.getLevel();var a=EcosystemData.get(level).add(h.absolutePos(new BlockPos(32,32,32)),com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.clock.restore(0,5600);
  var pos=a.pos.offset(8,8,0);level.setBlock(pos,ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);((LocalSunBlockEntity)level.getBlockEntity(pos)).initialize();a.synchronizeSolar(level);
  h.assertTrue(a.solar()!=null,"Local Sun attached");var context=new ShoreDebug.Context(level,a,a,a.id);
  for(var w:DebugEnvironment.WeatherOverride.values()){
   String result=ShoreDebug.execute(context,"weather_"+w.name(),new JsonObject(),true);h.assertTrue(result.equals("OK"),"Inspector action accepted: "+w);
   var state=a.solar().state();h.assertTrue(a.debugEnvironment().weather==w,"Override reached owning Anchor");
   if(w==DebugEnvironment.WeatherOverride.CLEAR)h.assertTrue(state.rain()==0&&state.cloudiness()<=.05,"CLEAR removes rain and leaves only clear-sky cloud coverage");
   if(w==DebugEnvironment.WeatherOverride.RAIN||w==DebugEnvironment.WeatherOverride.SNOW||w==DebugEnvironment.WeatherOverride.STORM)h.assertTrue(state.rain()>.7,"Forced precipitation immediate: "+w);
   if(w==DebugEnvironment.WeatherOverride.STORM){h.assertTrue(state.cloudiness()>.85&&a.debugEnvironment().forcedLightning==a.clock.now(),"STORM includes immediate lightning");long start=a.debugEnvironment().weatherSinceUnits;ShoreDebug.execute(context,"weather_STORM",new JsonObject(),true);h.assertTrue(a.debugEnvironment().weatherSinceUnits==start,"Repeated click does not restart storm");}
  }
  level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);EcosystemData.get(level).remove(level,a.pos);h.succeed();
 }
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=40)
 public static void ecosystemInspectorPacketExecutesWithoutAnIndividualSelection(GameTestHelper h)throws Exception{
  var level=h.getLevel();var data=EcosystemData.get(level);var a=data.add(h.absolutePos(new BlockPos(32,32,32)),com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.clock.restore(0,5600);
  var pos=a.pos.offset(8,8,0);level.setBlock(pos,ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);((LocalSunBlockEntity)level.getBlockEntity(pos)).initialize();a.synchronizeSolar(level);
  var player=new net.neoforged.neoforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"BetaWeatherQA"));player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);player.setPos(a.pos.getX()+.5,a.pos.getY()+.5,a.pos.getZ()+.5);
  com.taremon.shores.network.InspectorNetwork.open(player,a.pos);
  var handle=com.taremon.shores.network.InspectorNetwork.class.getDeclaredMethod("handle",net.minecraft.server.level.ServerPlayer.class,String.class);handle.setAccessible(true);
  for(var weather:DebugEnvironment.WeatherOverride.values()){
   var packet=new JsonObject();packet.addProperty("action","debug_execute");packet.addProperty("debugAction","weather_"+weather.name());handle.invoke(null,player,packet.toString());
   h.assertTrue(a.debugEnvironment().weather==weather,"Actual UI packet must execute in Anchor workspace without selected individual: "+weather);
   if(weather==DebugEnvironment.WeatherOverride.STORM)h.assertTrue(a.solar().state().rain()==1,"Network route forces storm");
  }
  for(String action:new String[]{"tide_HIGH","waves_STORM","wind_N","light_1.25","temperature_0.1"}){var packet=new JsonObject();packet.addProperty("action","debug_execute");packet.addProperty("debugAction",action);handle.invoke(null,player,packet.toString());}
  h.assertTrue(a.debugEnvironment().tide==DebugEnvironment.TideOverride.HIGH&&a.debugEnvironment().waves==DebugEnvironment.WaveOverride.STORM&&a.debugEnvironment().wind==DebugEnvironment.WindOverride.N&&a.debugEnvironment().lightMultiplier==1.25&&a.debugEnvironment().temperatureOffset==.1,"All environmental debug controls follow the same correct route");
  var denied=new JsonObject();denied.addProperty("action","debug_execute");denied.addProperty("debugAction","weather_CLEAR");denied.addProperty("selected",java.util.UUID.randomUUID().toString());handle.invoke(null,player,denied.toString());h.assertTrue(a.debugEnvironment().weather==DebugEnvironment.WeatherOverride.STORM,"Cannot override a different target");denied.remove("selected");player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);handle.invoke(null,player,denied.toString());h.assertTrue(a.debugEnvironment().weather==DebugEnvironment.WeatherOverride.STORM,"Survival remains read-only");
  handle.invoke(null,player,"{\"action\":\"close\"}");level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);data.remove(level,a.pos);h.succeed();
 }
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=40)
 public static void physicalLarvaeAndRemainsHaveClearanceAndPreserveMatter(GameTestHelper h){
  var level=h.getLevel();var data=EcosystemData.get(level);var a=data.add(h.absolutePos(new BlockPos(32,32,32)),com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.simulationRate(0);var at=a.pos.offset(2,1,2);level.setBlock(at.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(at,Blocks.WATER.defaultBlockState(),3);a.simulationRate(2);StaticGeometry321GameTests.readyFixture(a,level);
  var planula=ShoreContent.CNIDARIAN.get().create(level);planula.setPos(at.getX()+.5,at.getY()+.5,at.getZ()+.5);planula.initialize(a,com.taremon.shores.ecology.CnidarianMorph.JELLYFISH,false);planula.born(.08,com.taremon.shores.ecology.CnidarianMorph.JELLYFISH);h.assertTrue(!planula.canBeCollidedWith()&&!planula.isPushable()
      &&planula.getDimensions(planula.getPose()).width()>=.18,
      "PLANULA retains native physical bounds and the current soft mobile-organism contact policy");
  // A soft contact policy between animals must still collide with real solid terrain.
  a.simulationRate(0);
  h.assertTrue(level.setBlock(at.east(),Blocks.STONE.defaultBlockState(),2),
      "Paused fixture installs a genuine solid wall");
  TerrainFixture.resume(level,a,2);
  level.addFreshEntity(planula);
  double startX=planula.getX(),held=planula.cycle.mass();
  h.assertTrue(Math.abs(planula.getBoundingBox().getXsize()-.25)<1e-6,
      "Birth publishes native larval bounds before the first entity tick");
  planula.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(2,0,0));
  h.assertTrue(planula.getX()>startX&&planula.getBoundingBox().maxX<=at.getX()+1+1e-6
      &&level.noCollision(planula,planula.getBoundingBox().deflate(1e-6)),
      "The native mobile larva actually travels but cannot penetrate a solid wall");
  h.assertTrue(planula.cycle.mass()==held,"Physical clearance does not delete or mint larval tissue");
  var sponge=ShoreContent.BORING_SPONGE.get().create(level);sponge.setPos(at.getX()+.5,at.getY()+.1,at.getZ()+.5);sponge.initializeManual(a);level.addFreshEntity(sponge);h.assertTrue(sponge.canBeCollidedWith()&&!com.taremon.shores.biology.SessileClearance.free(level,a,sponge.getBoundingBox(),null),"A sponge reserves its physical space");h.assertTrue(com.taremon.shores.biology.SessileClearance.free(level,a,sponge.getBoundingBox().move(2,0,0),null),"Adjacent free space remains available");sponge.cycle.newborn(.08);h.assertTrue(sponge.getDimensions(sponge.getPose()).width()==.25,"Propagule bounds match its small visual immediately");
  for(int i=0;i<100&&com.taremon.anchorlib.time.SimulationWorkGate.maintenance(level.getGameTime(),sponge.getUUID(),20);i++)sponge.setUUID(java.util.UUID.randomUUID());sponge.setDeltaMovement(new net.minecraft.world.phys.Vec3(.002,0,0));double x=sponge.getX();a.clock.advance(level.getGameTime()+1,true);sponge.tick();h.assertTrue(sponge.getX()>x,"Propulsion runs between maintenance passes");sponge.discard();
  var first=ShoreContent.CARCASS.get().create(level);var second=ShoreContent.CARCASS.get().create(level);for(var c:java.util.List.of(first,second)){c.initialize(a.id,java.util.UUID.randomUUID(),com.taremon.shores.ecology.ShoreMorph.TURBAN_SNAIL,1);c.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);level.addFreshEntity(c);}h.assertTrue(!first.canBeCollidedWith()&&!second.canBeCollidedWith()
      &&first.getBoundingBox().getXsize()>0&&first.getBoundingBox().getYsize()>0,
      "Soft remains retain native physical bounds without blocking feeding animals");
  first.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(2,0,0));
  h.assertTrue(first.getBoundingBox().maxX<=at.getX()+1+1e-6&&first.mass()==1,
      "Actual terrain stops a soft corpse without deleting its finite mass");
  first.setPos(second.position());first.advanceDecay(a,100000);second.advanceDecay(a,100000);
  h.assertTrue(first.skeleton()&&second.skeleton()&&first.canCollideWith(second),
      "Real skeletons retain their specialized mutual contact policy");for(int i=0;i<30;i++){a.clock.advance(level.getGameTime()+i+2,true);first.tick();second.tick();}h.assertTrue(first.position().distanceToSqr(second.position())>.02,"Legacy exact overlaps separate");first.advanceDecay(a,100000);h.assertTrue(first.skeleton()&&first.canCollideWith(second)&&first.mass()==.25,"Skeletal conversion retains physical bounds and paid quarter");first.discard();second.discard();planula.discard();data.remove(level,a.pos);h.succeed();
 }
}

