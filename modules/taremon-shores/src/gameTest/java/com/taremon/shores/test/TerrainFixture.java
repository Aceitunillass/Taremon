package com.taremon.shores.test;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
/** QA-only: finish authored terrain setup before a test asks Resume to run animals. No game code uses this. */
final class TerrainFixture {
 static void ready(ServerLevel l,EcosystemData.Anchor a){var snapshot=a.structure().snapshot();snapshot.begin();snapshot.step(new com.taremon.anchorlib.environmentmodule.structure.StructureSnapshot.Access(){public boolean loaded(int x,int z){return l.getChunkSource().getChunkNow(x>>4,z>>4)!=null;}public int state(int x,int y,int z){return Block.getId(y<l.getMinBuildHeight()||y>=l.getMaxBuildHeight()?net.minecraft.world.level.block.Blocks.AIR.defaultBlockState():l.getBlockState(new BlockPos(x,y,z)));}},snapshot.capacity()+1);}
 static void moon(ServerLevel l,EcosystemData.Anchor a){var pos=a.pos.offset(8,6,8);l.setBlock(pos,com.taremon.shores.ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);var sun=(com.taremon.anchorlib.environmentmodule.sky.LocalSunBlockEntity)l.getBlockEntity(pos);if(sun==null)throw new AssertionError("Authored moon fixture needs paused terrain edits");sun.initialize();sun.modules().setItem(0,new net.minecraft.world.item.ItemStack(com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get()));a.synchronizeSolar(l);if(!a.oceanEnabled())throw new AssertionError("Real Tidal Moon must enable currents");}
 /** Prepare real terrain/optics without advancing the simulation clock or seeding biology. */
 static void resume(ServerLevel l,EcosystemData.Anchor a,int rate){
  a.simulationRate(rate);
  for(int i=0;i<20&&a.structure().preparing();i++)StaticGeometry321GameTests.readyFixture(a,l);
  if(a.structure().preparing()||a.paused())throw new net.minecraft.gametest.framework.GameTestAssertException("Fixture did not finish real Anchor preparation: "+a.structure().status());
 }
 static void resumeWhenReady(net.minecraft.gametest.framework.GameTestHelper h,EcosystemData.Anchor a,int rate,Runnable action){
  a.simulationRate(rate);StaticGeometry321GameTests.readyFixture(a,h.getLevel());awaitReady(h,a,action);
 }
 private static void awaitReady(net.minecraft.gametest.framework.GameTestHelper h,EcosystemData.Anchor a,Runnable action){
  if(!a.structure().preparing()&&!a.paused()){action.run();return;}
  // The enclosing GameTest retains its authored timeout. A second arbitrary 40-tick
  // deadline truncated legitimate budgeted structural/optical preparation.
  h.runAfterDelay(1,()->{StaticGeometry321GameTests.readyFixture(a,h.getLevel());awaitReady(h,a,action);});
 }
 private TerrainFixture(){}
}

