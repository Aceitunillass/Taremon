package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import java.lang.reflect.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import org.joml.Matrix4f;
import java.nio.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.environmentmodule.client.CoastalGroundRegressionTest.*;
/** Paired versions of the real WaveRenderer.update; same seeded ClientLevel and clocks, not game FPS. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class WaveScaleBenchmarkTest {
 static final class WaterCamera extends Camera {@Override public net.minecraft.world.level.material.FogType getFluidInCamera(){return net.minecraft.world.level.material.FogType.WATER;}}
 @Test void submergedRendererKeepsAllPhysicsColumnsButOnlyBuildsVisibleWater()throws Exception{java.nio.file.Files.createDirectories(java.nio.file.Path.of("build/validation/beta3244"));run("submerged_ocean","018r1",new StringBuilder());}
 final NativeGpuParityTest graphics=new NativeGpuParityTest();
 @org.junit.jupiter.api.BeforeEach void start()throws Exception{graphics.start();}
 @org.junit.jupiter.api.AfterEach void stop()throws Exception{graphics.stop();}
 @Test void compareFullRendererAtActualAnchorScale()throws Exception{
  String version=System.getProperty("taremon.waveVersion","current");
  var output=java.nio.file.Path.of("build/validation/beta3244");java.nio.file.Files.createDirectories(output);
  var csv=new StringBuilder("version,scene,frame,update_ns,allocated_bytes,structural_reads,vertex_bytes,index_bytes,rebuilds,changed,reused,quads,arena_bytes\n");
  for(String scene:List.of("ocean","coast","small_pool"))run(scene,version,csv);
  java.nio.file.Files.writeString(output.resolve("renderer-"+version+".csv"),csv);
 }
 void run(String scene,String version,StringBuilder csv)throws Exception{
 boolean uneven=false,voidEdge=false;

  var originalTags=net.minecraft.core.registries.BuiltInRegistries.FLUID.getTags().collect(java.util.stream.Collectors.toMap(pair->pair.getFirst(),pair->pair.getSecond().stream().toList()));
  var originalHolder=get(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder");
  net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(Map.of(net.minecraft.tags.FluidTags.WATER,List.of(net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_WATER.builtInRegistryHolder()),net.minecraft.tags.FluidTags.LAVA,List.of(net.minecraft.world.level.material.Fluids.LAVA.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_LAVA.builtInRegistryHolder())));set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",net.minecraft.core.Holder.direct(new net.neoforged.neoforge.fluids.FluidType(net.neoforged.neoforge.fluids.FluidType.Properties.create())));var previous=Minecraft.getInstance();var mc=bare(FakeMinecraft.class);var level=bare(FakeLevel.class);lights=bare(LevelLightEngine.class);
  var contents=bare(SpriteContents.class);set(SpriteContents.class,contents,"name",ResourceLocation.withDefaultNamespace("block/water_still"));set(SpriteContents.class,contents,"width",16);set(SpriteContents.class,contents,"height",16);
  sprite=bare(TextureAtlasSprite.class);set(TextureAtlasSprite.class,sprite,"contents",contents);set(TextureAtlasSprite.class,sprite,"u0",0f);set(TextureAtlasSprite.class,sprite,"u1",1f);set(TextureAtlasSprite.class,sprite,"v0",0f);set(TextureAtlasSprite.class,sprite,"v1",1f);
  var player=bare(LocalPlayer.class);set(Entity.class,player,"position",new net.minecraft.world.phys.Vec3(12,74,18));mc.level=level;mc.player=player;set(Minecraft.class,mc,"levelRenderer",bare(FakeLevelRenderer.class));
  var renderer=bare(GameRenderer.class);var camera=scene.equals("submerged_ocean")?new WaterCamera():new Camera();set(Camera.class,camera,"position",new net.minecraft.world.phys.Vec3(12,74,18));set(GameRenderer.class,renderer,"mainCamera",camera);set(Minecraft.class,mc,"gameRenderer",renderer);set(Minecraft.class,null,"instance",mc);
  boolean saved=savedStates!=null;var geometry=saved?AnchorGeometry.LEGACY:AnchorGeometry.CUBE_75;int anchorY=saved?3:64;long sun=saved?BlockPos.asLong(13,18,-4):BlockPos.asLong(0,100,0);var profile=new LocalSkyProfile(sun,saved?13.5:0,saved?-3.5:0,saved?30:37.5,16,5600,0,0,true,geometry);var climate=new LocalClimateView(sun,anchorY,0,1,5600,.5,1,.5,-2,0,1);
  if(voidEdge){savedStates=new HashMap<>();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)savedStates.put(BlockPos.asLong(x,64,z),Blocks.WATER.defaultBlockState());}
  if(uneven){savedStates=new HashMap<>();for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++)for(int y=60;y<=64;y++)savedStates.put(BlockPos.asLong(x,y,z),Blocks.SAND.defaultBlockState());for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){savedStates.put(BlockPos.asLong(x,64,z),Blocks.AIR.defaultBlockState());savedStates.put(BlockPos.asLong(x,63,z),Blocks.WATER.defaultBlockState());}savedStates.put(BlockPos.asLong(0,64,0),Blocks.WATER.defaultBlockState());}
  var surfaceType=Class.forName(WaveRenderer.class.getName()+"$Surface");var constructor=surfaceType.getDeclaredConstructor(LocalSkyProfile.class);constructor.setAccessible(true);var surface=constructor.newInstance(profile);
  @SuppressWarnings("unchecked") var surfaces=(Map<Long,Object>)get(WaveRenderer.class,null,"surfaces");surfaces.clear();surfaces.put(sun,surface);
  var xs=(int[])get(surfaceType,surface,"x");var zs=(int[])get(surfaceType,surface,"z");var mask=(int[])get(surfaceType,surface,"mask");var ys=(int[])get(surfaceType,surface,"waterY");var positions=(BlockPos[])get(surfaceType,surface,"positions");var edges=(double[])get(surfaceType,surface,"edges");int index=profile.geometry().index(0)%profile.geometry().horizontalCount();mask[index]=511;xs[index]=zs[index]=0;
  var source=new it.unimi.dsi.fastutil.longs.LongOpenHashSet();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){int i=index*9+(x+1)*3+z+1;ys[i]=uneven&&(x!=0||z!=0)?63:64;positions[i]=new BlockPos(x,ys[i],z);edges[i]=1;source.add(positions[i].asLong());}
  if(saved){Arrays.fill(mask,0);Arrays.fill(positions,null);source.clear();var bounds=new WaveAnchorBounds(geometry,13,anchorY,-4);var phases=(double[])get(surfaceType,surface,"phases");var waves=(WavePhaseCache)get(surfaceType,surface,"waves");for(int tile=0;tile<mask.length;tile++){long key=geometry.keyAtIndex(tile);xs[tile]=(int)Math.floor(profile.centerX()+3*CellKey3D.x(key));zs[tile]=(int)Math.floor(profile.centerZ()+3*CellKey3D.z(key));for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int x=xs[tile]+dx,z=zs[tile]+dz,bit=(dx+1)*3+dz+1,i=tile*9+bit;for(int y=34;y>=-28;y--){var p=new BlockPos(x,y,z);if(bounds.contains(p)&&level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)&&!level.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER)){mask[tile]|=1<<bit;positions[i]=p;ys[i]=y;edges[i]=WaveVisualShape.edgeWeight(bounds,x,z);source.add(p.asLong());waves.phase(x+.5,z+.5,phases,i*3);break;}}}}}
  set(surfaceType,surface,"wet",WaveVisibilityBounds.wet(xs,zs,mask,ys));((BitSet)get(surfaceType,surface,"pendingSurvey")).clear();set(WaveRenderer.class,null,"replaced",source);var active=(it.unimi.dsi.fastutil.longs.LongSet)get(WaveRenderer.class,null,"activeWater");active.clear();active.addAll(source);
  set(LocalSkyController.class,null,"profiles",List.of(profile));set(LocalSkyController.class,null,"climates",Map.of(sun,climate));set(LocalSkyController.class,null,"receivedAt",0L);set(WaveRenderer.class,null,"frustum",null);
  var update=WaveRenderer.class.getDeclaredMethod("update",float.class,boolean.class);update.setAccessible(true);

  benchmarkRadius=scene.equals("small_pool")?7:37;benchmarkMaxX=scene.equals("coast")?0:37;
  Arrays.fill(mask,0);Arrays.fill(positions,null);source.clear();var phases=(double[])get(surfaceType,surface,"phases");var waves=(WavePhaseCache)get(surfaceType,surface,"waves");
  for(int tile=0;tile<mask.length;tile++){long key=geometry.keyAtIndex(tile);xs[tile]=3*CellKey3D.x(key);zs[tile]=3*CellKey3D.z(key);for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int x=xs[tile]+dx,z=zs[tile]+dz,bit=(dx+1)*3+dz+1,i=tile*9+bit;var pos=new BlockPos(x,64,z);if(level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)){mask[tile]|=1<<bit;positions[i]=pos;ys[i]=64;edges[i]=WaveVisualShape.edgeWeight(new WaveAnchorBounds(geometry,0,64,0),x,z);source.add(pos.asLong());waves.phase(x+.5,z+.5,phases,i*3);}}}
  set(surfaceType,surface,"wet",WaveVisibilityBounds.wet(xs,zs,mask,ys));set(WaveRenderer.class,null,"replaced",source);active.clear();active.addAll(source);
  var queries=(FrameWaveQueries)get(WaveRenderer.class,null,"queries");var thread=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
  try(var shader=graphics.shader("anchorlib_environment:local_waves",DefaultVertexFormat.PARTICLE)) {
   EnvironmentShaders.waves=shader;
   for(int f=0;f<240;f++){
    if(scene.equals("submerged_ocean")){RenderSystem.setShaderFogEnd(8);set(Camera.class,camera,"position",new net.minecraft.world.phys.Vec3(0,64.5,0));}
    set(LocalSkyController.class,null,"environments",Map.of(sun,new EnvironmentView(sun,true,1,2500+f/3.,1,0,0,.5,0,0,0,1,3,2,-100000)));
    WaveDiagnostics.beginFrame();long reads=queries.structuralReads,allocation=thread.getThreadAllocatedBytes(Thread.currentThread().threadId()),start=System.nanoTime();update.invoke(null,0f,false);long elapsed=System.nanoTime()-start;allocation=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-allocation;
    var q=(WaveQuadOrder)get(surfaceType,surface,"quads");var cache=(WaveGeometryCache)get(surfaceType,surface,"cache");
    if(scene.equals("submerged_ocean")){assertTrue(cache.size()<350,"Fog-hidden source columns must not produce GPU geometry");assertTrue(((it.unimi.dsi.fastutil.longs.LongSet)get(WaveRenderer.class,null,"replaced")).size()>5000,"Culling must not remove physical water or request terrain rebuilds");}
    if(f>=60)csv.append(version+","+scene+","+f+","+elapsed+","+allocation+","+(queries.structuralReads-reads)+","+WaveDiagnostics.vertexBytes+","+WaveDiagnostics.indexBytes+","+WaveDiagnostics.rebuilds+","+WaveDiagnostics.regenerated+","+WaveDiagnostics.reused+","+q.count()+","+cache.sparseArena().usedBytes()+"\n");
   }
   var cache=(WaveGeometryCache)get(surfaceType,surface,"cache");var slots=(Map<?,?>)get(WaveGeometryCache.class,cache,"slots");assertTrue(((WaveQuadOrder)get(surfaceType,surface,"quads")).count()>0);
   var digest=java.security.MessageDigest.getInstance("SHA-256");try(var mesh=cache.assemble((Collection<BlockPos>)(Collection<?>)slots.keySet(),new WaveQuadOrder(),12,-26,18)){digest.update(mesh.vertexBuffer().duplicate());digest.update(mesh.indexBuffer().duplicate());}
   java.nio.file.Files.writeString(java.nio.file.Path.of("build/validation/beta3244/geometry-"+version+"-"+scene+".sha256"),java.util.HexFormat.of().formatHex(digest.digest()));
  } finally {RenderSystem.setShaderFogEnd(Float.MAX_VALUE);EnvironmentShaders.waves=null;WaveRenderer.clear();LocalSkyController.clear();benchmarkRadius=-1;covered.clear();savedStates=null;set(Minecraft.class,null,"instance",previous);net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(originalTags);set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",originalHolder);}
 }
}
