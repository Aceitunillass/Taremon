package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
class WeatherVisibilityTest {
 @BeforeAll static void bootstrap(){WeatherBufferLifecycleTest.bootstrap();}
 static final class World implements BlockGetter {
  final Map<BlockPos,BlockState> states=new HashMap<>();
  public BlockState getBlockState(BlockPos p){return states.getOrDefault(p,Blocks.AIR.defaultBlockState());}
  public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
  public BlockEntity getBlockEntity(BlockPos p){return null;}
  public int getHeight(){return 384;}public int getMinBuildHeight(){return -64;}
 }
 @Test void newlyPlacedCoversRejectWaterWithoutWaitingForTheSurfaceCache(){var w=new World();var at=new BlockPos(0,1,0);assertTrue(WaterOcclusion.openColumn(w,at,1.5));w.states.put(at,Blocks.WHITE_CONCRETE.defaultBlockState());assertFalse(WaterOcclusion.openColumn(w,at,1.5));w.states.remove(at);w.states.put(at.above(),Blocks.STONE.defaultBlockState());assertTrue(WaterOcclusion.openColumn(w,at,1.5));assertFalse(WaterOcclusion.openColumn(w,at,2.5));w.states.put(at,Blocks.STONE_SLAB.defaultBlockState());assertFalse(WaterOcclusion.openColumn(w,at,1.25));w.states.clear();assertTrue(WaterOcclusion.openColumn(w,at,2.5));}
 @Test void realRainAndSnowAreShortIndependentSpritesWithCroppedVanillaTextures()throws Exception{
  JsonObject fixtures=new JsonObject();for(boolean snow:new boolean[]{false,true})for(double time:new double[]{0,8})try(var bytes=new ByteBufferBuilder(32768)){
   var builder=new BufferBuilder(bytes,VertexFormat.Mode.QUADS,WeatherBufferLifecycleTest.layer(snow?"SNOW":"RAIN").format());for(int sample=0;sample<64;sample++)LocalWeatherRenderer.precipitationParticles(new PoseStack(),builder,(sample%8-3.5)*.7,(sample/8-3.5)*.7,0,8,1,snow,time,sample,15728880,new net.minecraft.world.phys.Vec3(1,0,0),new net.minecraft.world.phys.Vec3(0,1,0),0,0,v->true);
   try(var mesh=builder.buildOrThrow()){int count=mesh.drawState().vertexCount();assertTrue(count>256&&count<=1024);assertEquals(0,count%4);assertEquals(28,mesh.drawState().format().getVertexSize());var data=mesh.vertexBuffer().order(ByteOrder.nativeOrder());JsonArray faces=new JsonArray();var footprints=new HashSet<String>();for(int face=0;face<count/4;face++){JsonObject f=new JsonObject();JsonArray xyz=new JsonArray(),uv=new JsonArray();double minY=100,maxY=-100,cx=0,cz=0;for(int i=0;i<4;i++){int p=(face*4+i)*28;for(int a=0;a<3;a++)xyz.add(data.getFloat(p+a*4));cx+=data.getFloat(p)/4;cz+=data.getFloat(p+8)/4;minY=Math.min(minY,data.getFloat(p+4));maxY=Math.max(maxY,data.getFloat(p+4));uv.add(data.getFloat(p+12));uv.add(data.getFloat(p+16));assertEquals(255,data.get(p+20)&255);}assertTrue(maxY-minY<.6,"No tall rain/snow column geometry");footprints.add(cx+":"+cz);f.add("xyz",xyz);f.add("uv",uv);int rgba=data.getInt(face*4*28+20);f.addProperty("color",Integer.toUnsignedLong((rgba&0xff000000)|(rgba&255)<<16|(rgba&0xff00)|(rgba>>>16&255)));faces.add(f);}assertEquals(count/4,footprints.size(),"Each sprite has a distinct horizontal position");assertTrue(data.getFloat(28+12)-data.getFloat(12)<.1,"UV crops a vanilla sprite instead of a full sheet");fixtures.add((snow?"snow":"rain")+"_"+(int)time,faces);}
  }Path p=Path.of("build/validation/weather-columns.json");Files.createDirectories(p.getParent());Files.writeString(p,new Gson().toJson(fixtures));
 }
 @Test void particleMotionFallsAndHasIndependentPhasesAndPausedPositions(){for(boolean snow:new boolean[]{false,true}){var first=PrecipitationMotion.at(0,0,0,20,snow,0,100,0,0);var paused=PrecipitationMotion.at(0,0,0,20,snow,0,100,0,0);var next=PrecipitationMotion.at(0,0,0,20,snow,1,100,0,0);assertEquals(first,paused);assertTrue(next.y()<first.y());var other=PrecipitationMotion.at(0,0,0,20,snow,0,101,0,0);assertNotEquals(first.y(),other.y());assertNotEquals(first.x(),other.x());assertNotEquals(first.z(),other.z());}}

 @Test void realLightningHasVisibleCrossPlanesFromBothHorizontalAxes()throws Exception{
  try(var bytes=new ByteBufferBuilder(8192)){var buffers=new WeatherBufferLifecycleTest.CpuBuffers(bytes);LocalWeatherRenderer.lightning(new PoseStack(),buffers,WeatherBufferLifecycleTest.profile(),WeatherBufferLifecycleTest.climate(),WeatherBufferLifecycleTest.strike());var builder=(BufferBuilder)buffers.getBuffer(WeatherBufferLifecycleTest.layer("LAYER"));
   try(var mesh=builder.buildOrThrow()){assertEquals(56,mesh.drawState().vertexCount());var data=mesh.vertexBuffer().order(ByteOrder.nativeOrder());double areaXY=0,areaZY=0;JsonArray faces=new JsonArray();for(int f=0;f<14;f++){JsonObject face=new JsonObject();JsonArray xyz=new JsonArray();double[][] v=new double[4][3];for(int j=0;j<4;j++)for(int a=0;a<3;a++){v[j][a]=data.getFloat((f*4+j)*16+a*4);xyz.add(v[j][a]);}for(int j=0;j<4;j++){int n=(j+1)%4;areaXY+=Math.abs(v[j][0]*v[n][1]-v[n][0]*v[j][1]);areaZY+=Math.abs(v[j][2]*v[n][1]-v[n][2]*v[j][1]);}int rgba=data.getInt(f*4*16+12);face.add("xyz",xyz);face.addProperty("color",Integer.toUnsignedLong((rgba&0xff000000)|(rgba&255)<<16|(rgba&0xff00)|(rgba>>>16&255)));faces.add(face);}assertTrue(areaXY>1&&areaZY>1);Path p=Path.of("build/validation/weather-lightning.json");Files.createDirectories(p.getParent());Files.writeString(p,new Gson().toJson(faces));}
  }
 }

}
