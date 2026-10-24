package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.nio.*;
import static org.junit.jupiter.api.Assertions.*;
class WaterRepair018R1Test {
 private static void vertex(VertexConsumer b,float x,float y,float z,float v){b.addVertex(x,y,z).setColor(40,80,120,160).setUv(x,v).setLight(0xf000f0).setNormal(0,1,0);}
 @Test void keepsWallsAndBottomButRemovesBothDirectionsOfTheOriginalCap(){
  for(int blockY:new int[]{-17,0,15,64})try(var arena=new ByteBufferBuilder(8192)){
   int floor=blockY&15;var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.BLOCK);var f=WaveFluidVertices.wrap(b,blockY,.25f);
   // Sloping top and its inward copy must both disappear.
   for(int direction=0;direction<2;direction++)for(int i=0;i<4;i++)vertex(f,i%2,floor+.8f+i*.02f,i/2,.3f);
   for(int side=0;side<4;side++){vertex(f,0,floor+.001f,0,.75f);vertex(f,1,floor+.001f,0,.75f);vertex(f,1,floor+.85f,0,.325f);vertex(f,0,floor+.88f,0,.31f);}
   for(int i=0;i<4;i++)vertex(f,i%2,floor+.001f,i/2,.5f);
   try(var mesh=b.build()){assertEquals(20,mesh.drawState().vertexCount());var data=mesh.vertexBuffer().order(ByteOrder.nativeOrder());int stride=DefaultVertexFormat.BLOCK.getVertexSize();for(int i=0;i<20;i++){int at=i*stride;float y=data.getFloat(at+4);assertTrue(Math.abs(y-floor-1)<1e-6||Math.abs(y-floor-.001f)<2e-6);if(y>floor+.1f)assertEquals(.25f,data.getFloat(at+20),1e-6);assertEquals(160,data.get(at+15)&255);}}
  }
 }
 @Test void fogCullsOnlyFullyHiddenColumnsAndKeepsBoundaryCoverage(){
  assertTrue(WaveDrawBounds.visible(0,64.5,0,23,0,65,67,24));assertFalse(WaveDrawBounds.visible(0,64.5,0,30,0,65,67,24));assertFalse(WaveDrawBounds.visible(0,10,0,0,0,65,67,24));assertTrue(WaveDrawBounds.visible(0,10,0,0,0,65,67,Double.POSITIVE_INFINITY));
  int count=0;for(int x=-46;x<=46;x++)for(int z=-46;z<=46;z++)if(WaveDrawBounds.visible(0,64.5,0,x,z,65,67,8))count++;assertTrue(count<350,"Dense fog must bound the graphical work even in a 93-block Anchor");
 }
 @Test void wavesClipAtCeilingsInsteadOfTogglingTheirTerrainOwnership(){
  WeatherBufferLifecycleTest.bootstrap();var q=new FrameWaveQueries();var solid=net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();q.beginPersistent(new FrameWaveQueries.Access(){public boolean loaded(BlockPos p){return true;}public net.minecraft.world.level.block.state.BlockState state(BlockPos p){return p.getY()==66?solid:net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();}public net.minecraft.world.level.material.FluidState fluid(BlockPos p){return state(p).getFluidState();}public net.minecraft.world.phys.shapes.VoxelShape shape(BlockPos p,net.minecraft.world.level.block.state.BlockState s){return p.getY()==66?net.minecraft.world.phys.shapes.Shapes.block():net.minecraft.world.phys.shapes.Shapes.empty();}public int light(BlockPos p){return 240;}public boolean lightReady(BlockPos p){return true;}});
  assertEquals(65.5,q.ceiling(new BlockPos(0,65,0),65.5));assertEquals(66,q.ceiling(new BlockPos(0,65,0),68));long reads=q.structuralReads;for(int i=0;i<100;i++)assertEquals(66,q.ceiling(new BlockPos(0,65,0),68));assertEquals(reads,q.structuralReads);
 }
}
