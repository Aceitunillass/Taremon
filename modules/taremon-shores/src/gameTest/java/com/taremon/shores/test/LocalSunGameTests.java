package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_animation_qa") @PrefixGameTestTemplate(false)
public final class LocalSunGameTests {
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=60) public static void visualSunRegistersPersistsAndDoesNotChangeTimeOrEcology(GameTestHelper h){
  var level=h.getLevel();var pos=h.absolutePos(new BlockPos(32,32,32));var anchorPos=pos.offset(0,-2,0);
  var anchor=EcosystemData.get(level).add(anchorPos,com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);h.assertTrue(anchor!=null,"Test Anchor");anchor.simulationRate(0);
  long day=level.getDayTime();int anchorCount=EcosystemData.get(level).anchors.size();
  level.setBlock(pos,ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);var sun=(LocalSunBlockEntity)level.getBlockEntity(pos);sun.initialize();var p=sun.profile();
  h.assertTrue(p.anchorBound()&&p.localDayLengthTicks()==5600&&p.centerX()==anchorPos.getX()+.5&&p.centerZ()==anchorPos.getZ()+.5,"Sun binds only visual profile to nearest Anchor");
  var old=LocalSunData.encode(p);old.remove("AnchorBound");var legacy=LocalSunData.decode(old);var migrated=LocalSunData.bind(level,legacy);h.assertTrue(migrated.anchorBound()&&migrated.epoch()==p.epoch()&&migrated.offset()==p.offset(),"Existing 2.7.0 sun adopts the real Anchor boundary without resetting its clock");
  h.assertTrue(LocalSunData.get(level).profiles().contains(p),"Registered beyond chunk visibility");
  var copy=new LocalSunBlockEntity(pos,sun.getBlockState());copy.loadWithComponents(sun.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
  h.assertTrue(copy.profile().equals(p),"BE save/load retains cycle and radii");
  h.assertTrue(level.getDayTime()==day&&EcosystemData.get(level).anchors.size()==anchorCount,"No global time/ecological mutation");
  h.assertTrue(sun.getBlockState().getLightEmission(level,pos)==14,"Decorative torch-strength block light; ecological clock remains independent");
  h.assertTrue(!sun.getBlockState().isSolid()&&sun.getBlockState().getCollisionShape(level,pos).isEmpty()&&sun.getBlockState().getLightBlock(level,pos)==0&&sun.getBlockState().propagatesSkylightDown(level,pos),"Visual sun never obstructs movement or skylight");
  level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);h.assertTrue(!LocalSunData.get(level).profiles().contains(p),"Breaking the sun removes its visual registry entry");
  EcosystemData.get(level).remove(level,anchorPos);h.succeed();
 }
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=40) public static void standaloneSunIsPlaceableWithoutAnchor(GameTestHelper h){
  var l=h.getLevel();var pos=h.absolutePos(new BlockPos(32,32,32));l.setBlock(pos,ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);var sun=(LocalSunBlockEntity)l.getBlockEntity(pos);sun.initialize();
  h.assertTrue(sun.profile()!=null&&LocalSunData.get(l).profiles().contains(sun.profile()),"Standalone aesthetic sun is valid");l.setBlock(pos,Blocks.AIR.defaultBlockState(),3);h.succeed();
 }
}
