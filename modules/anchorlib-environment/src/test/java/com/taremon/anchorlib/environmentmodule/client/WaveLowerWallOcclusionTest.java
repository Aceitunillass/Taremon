package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;
import java.nio.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.environmentmodule.client.CoastalGroundRegressionTest.*;
class WaveLowerWallOcclusionTest {
 @Test void lowerGapClipsAgainstActualStoneSlabsAndWaterWithoutHidingOpenAir()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var originalTags=net.minecraft.core.registries.BuiltInRegistries.FLUID.getTags().collect(java.util.stream.Collectors.toMap(pair->pair.getFirst(),pair->pair.getSecond().stream().toList()));net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(java.util.Map.of(net.minecraft.tags.FluidTags.WATER,java.util.List.of(net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_WATER.builtInRegistryHolder())));var previous=Minecraft.getInstance();var mc=bare(FakeMinecraft.class);mc.level=bare(FakeLevel.class);set(Minecraft.class,null,"instance",mc);
  var queries=(FrameWaveQueries)get(WaveRenderer.class,null,"queries");var method=WaveRenderer.class.getDeclaredMethod("lowerWall",VertexConsumer.class,WaveGeometryEmitter.Origin.class,WaveSprite.class,WaveSprite.class,BlockPos.class,int.class,double.class,double.class,double.class,float.class,float.class,float.class,float.class,int.class,boolean.class,double.class,boolean.class);method.setAccessible(true);
  var still=new WaveSprite(0,.5f,0,1,false,new Object());var flow=new WaveSprite(.5f,1,0,1,true,new Object());
  try{for(var block:new net.minecraft.world.level.block.Block[]{Blocks.AIR,Blocks.STONE,Blocks.SMOOTH_STONE_SLAB,Blocks.WATER}){
   var state=block.defaultBlockState();queries.clear();queries.beginPersistent(new FrameWaveQueries.Access(){public boolean loaded(BlockPos p){return true;}public BlockState state(BlockPos p){return state;}public net.minecraft.world.level.material.FluidState fluid(BlockPos p){return state.getFluidState();}public VoxelShape shape(BlockPos p,BlockState s){return s.getCollisionShape(mc.level,p);}public int light(BlockPos p){return 240;}public boolean lightReady(BlockPos p){return true;}});
   var out=new WaveGeometryCache.Slot();method.invoke(null,out,new WaveGeometryEmitter.Origin(0,0,0),still,flow,new BlockPos(0,64,0),3,64.25,64.75,65.125,.2f,.4f,.7f,.6f,0xf000f0,false,0d,true);int bytes=(int)get(WaveGeometryCache.Slot.class,out,"bytes");
   if(block==Blocks.STONE||block==Blocks.WATER)assertEquals(0,bytes,"Opaque or actual water coverage must not receive a duplicate lower side");else{assertTrue(bytes>0);var raw=((ByteBuffer)get(WaveGeometryCache.Slot.class,out,"buffer")).duplicate().order(ByteOrder.nativeOrder());float minimum=Float.POSITIVE_INFINITY,maximum=Float.NEGATIVE_INFINITY;for(int at=0;at<bytes;at+=28){minimum=Math.min(minimum,raw.getFloat(at+4));maximum=Math.max(maximum,raw.getFloat(at+4));}assertEquals(block==Blocks.AIR?64.25:64.5,minimum,1e-6);assertEquals(64.75,maximum,1e-6);}
  }}finally{net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(originalTags);queries.clear();set(Minecraft.class,null,"instance",previous);}
 }
}
