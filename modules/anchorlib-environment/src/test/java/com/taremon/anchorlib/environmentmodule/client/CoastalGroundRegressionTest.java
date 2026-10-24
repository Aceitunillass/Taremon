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
/** Runs the real WaveRenderer.update with a tiny in-memory ClientLevel and real GPU buffers. No full game/FPS claim. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class CoastalGroundRegressionTest {
 boolean uneven,voidEdge,floatingFilm,lowCeiling,outsideWater;BlockState invisibleWall,shortWall;double shortWallTop;int exposedCrests;
 @Test void crestAboveOneBlockWallRetainsItsVisibleSide()throws Exception{shortWall=Blocks.STONE.defaultBlockState();shortWallTop=66;voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();assertTrue(exposedCrests>0,"Fixture must exercise a crest above the opaque block");}
 @Test void crestAboveSlabRetainsItsVisibleSide()throws Exception{shortWall=Blocks.STONE_SLAB.defaultBlockState();shortWallTop=65.5;voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();assertTrue(exposedCrests>0,"Fixture must exercise a crest above the slab");}
 @Test void vanillaBarrierRetainsTheWholeVisibleWaveWall()throws Exception{invisibleWall=Blocks.BARRIER.defaultBlockState();voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 static final class BlackLightWall extends Block implements com.taremon.anchorlib.environmentmodule.field.LightBarrier {
  BlackLightWall(){super(net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(Blocks.BARRIER).mapColor(net.minecraft.world.level.material.MapColor.NONE));}
  @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
  @Override protected int getLightBlock(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p){return 15;}
 }
 @Test void opaqueInvisibleLightBarrierRetainsTheWholeVisibleWaveWall()throws Exception{var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;var type=net.minecraft.core.MappedRegistry.class;var frozen=get(type,registry,"frozen");var holders=get(type,registry,"unregisteredIntrusiveHolders");try{set(type,registry,"frozen",false);set(type,registry,"unregisteredIntrusiveHolders",new IdentityHashMap<>());invisibleWall=new BlackLightWall().defaultBlockState();invisibleWall.initCache();}finally{set(type,registry,"frozen",frozen);set(type,registry,"unregisteredIntrusiveHolders",holders);}voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}

 @Test void joinsUnmodifiedWaterOutsideTheWaveFootprintWithoutAOnePixelGap()throws Exception{outsideWater=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 @Test void waveUnderCeilingKeepsItsSurfaceOwnershipForTheWholeAnimation()throws Exception{lowCeiling=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 @Test void floatingFilmDoesNotHideSidesBelowOneBlock()throws Exception{floatingFilm=true;voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 @Test void voidCliffClosesVanillaCornerSeamAndRetainsWarmCaches()throws Exception{voidEdge=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 @Test void unevenCoastHasOneCoherentSurfacePerColumn()throws Exception{uneven=true;realRendererBuildsAnimatedCoastWithSparseBuffers();}
 final NativeGpuParityTest graphics=new NativeGpuParityTest();
 @org.junit.jupiter.api.BeforeEach void startGraphics()throws Exception{graphics.start();}
 @org.junit.jupiter.api.AfterEach void stopGraphics()throws Exception{graphics.stop();}
 net.minecraft.client.renderer.ShaderInstance shader(String id,com.mojang.blaze3d.vertex.VertexFormat f)throws Exception{return graphics.shader(id,f);}

 int waterTexture()throws Exception {
  var png=javax.imageio.ImageIO.read(graphics.assets.getInputStream(graphics.assets.getEntry("assets/minecraft/textures/block/water_still.png")));
  var bytes=MemoryUtil.memAlloc(16*16*4);try{for(int y=0;y<16;y++)for(int x=0;x<16;x++){int c=png.getRGB(x,y);bytes.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)(c>>>24));}bytes.flip();return texture(16,16,bytes);}finally{MemoryUtil.memFree(bytes);}
 }
 int texture(int width,int height,ByteBuffer bytes){int id=GL11.glGenTextures();RenderSystem.activeTexture(GL13.GL_TEXTURE0);com.mojang.blaze3d.platform.GlStateManager._bindTexture(id);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,width,height,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,bytes);return id;}

 static final sun.misc.Unsafe UNSAFE;
 static {try{var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);UNSAFE=(sun.misc.Unsafe)f.get(null);}catch(Exception e){throw new ExceptionInInitializerError(e);}}
 static Object get(Class<?> type,Object owner,String name)throws Exception{var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
 static void set(Class<?> type,Object owner,String name,Object value)throws Exception{var f=type.getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
 static <T>T bare(Class<T> type)throws Exception{return type.cast(UNSAFE.allocateInstance(type));}
 static Map<Long,BlockState> savedStates;
 static int benchmarkRadius=-1,benchmarkMaxX;
 static final Set<BlockPos> covered=new HashSet<>();
 static TextureAtlasSprite sprite;
 static LevelLightEngine lights;
 static final class FakeMinecraft extends Minecraft {
  FakeMinecraft(){super(null);}
  @Override public Function<ResourceLocation,TextureAtlasSprite> getTextureAtlas(ResourceLocation at){return id->sprite;}
 }
 static final class FakeLevel extends ClientLevel {
  FakeLevel(){super(null,null,null,null,0,0,null,null,false,0);}
  @Override public BlockState getBlockState(BlockPos p){if(benchmarkRadius>=0){if(p.getY()==64&&Math.abs(p.getX())<=benchmarkRadius&&Math.abs(p.getZ())<=benchmarkRadius&&p.getX()<=benchmarkMaxX)return Blocks.WATER.defaultBlockState();return p.getY()<=64?Blocks.SAND.defaultBlockState():Blocks.AIR.defaultBlockState();}if(covered.contains(p))return Blocks.STONE.defaultBlockState();if(savedStates!=null)return savedStates.getOrDefault(p.asLong(),Blocks.AIR.defaultBlockState());if(p.getY()==64&&Math.abs(p.getX())<=1&&Math.abs(p.getZ())<=1)return Blocks.WATER.defaultBlockState();return p.getY()<=64?Blocks.SAND.defaultBlockState():Blocks.AIR.defaultBlockState();}
  @Override public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
  @Override public boolean hasChunkAt(BlockPos p){return true;}
  @Override public boolean hasChunk(int x,int z){return true;}
  @Override public int getMinBuildHeight(){return -64;}
  @Override public int getHeight(){return 384;}
  @Override public long getGameTime(){return 0;}
  @Override public int getBrightness(LightLayer layer,BlockPos p){return 15;}
  @Override public LevelLightEngine getLightEngine(){return lights;}
  @Override public float getShade(Direction d,boolean shade){return d==Direction.UP?1:d==Direction.DOWN?.5f:d.getAxis()==Direction.Axis.Z?.8f:.6f;}
  @Override public int getBlockTint(BlockPos p,ColorResolver resolver){return 0xff235f83;}
 }
 static final class FakeLevelRenderer extends LevelRenderer implements com.taremon.anchorlib.environmentmodule.mixin.WaveViewAreaAccessor {
  FakeLevelRenderer(){super(null,null,null,null);}
  public ViewArea shores$viewArea(){return null;}
  @Override public void setSectionDirty(int x,int y,int z){}
 }
 @Test void realRendererBuildsAnimatedCoastWithSparseBuffers()throws Exception{
  var originalTags=net.minecraft.core.registries.BuiltInRegistries.FLUID.getTags().collect(java.util.stream.Collectors.toMap(pair->pair.getFirst(),pair->pair.getSecond().stream().toList()));
  var originalHolder=get(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder");
  net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(Map.of(net.minecraft.tags.FluidTags.WATER,List.of(net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_WATER.builtInRegistryHolder()),net.minecraft.tags.FluidTags.LAVA,List.of(net.minecraft.world.level.material.Fluids.LAVA.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_LAVA.builtInRegistryHolder())));set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",net.minecraft.core.Holder.direct(new net.neoforged.neoforge.fluids.FluidType(net.neoforged.neoforge.fluids.FluidType.Properties.create())));var previous=Minecraft.getInstance();var mc=bare(FakeMinecraft.class);var level=bare(FakeLevel.class);lights=bare(LevelLightEngine.class);
  var contents=bare(SpriteContents.class);set(SpriteContents.class,contents,"name",ResourceLocation.withDefaultNamespace("block/water_still"));set(SpriteContents.class,contents,"width",16);set(SpriteContents.class,contents,"height",16);
  sprite=bare(TextureAtlasSprite.class);set(TextureAtlasSprite.class,sprite,"contents",contents);set(TextureAtlasSprite.class,sprite,"u0",0f);set(TextureAtlasSprite.class,sprite,"u1",1f);set(TextureAtlasSprite.class,sprite,"v0",0f);set(TextureAtlasSprite.class,sprite,"v1",1f);
  var player=bare(LocalPlayer.class);set(Entity.class,player,"position",new net.minecraft.world.phys.Vec3(12,74,18));mc.level=level;mc.player=player;set(Minecraft.class,mc,"levelRenderer",bare(FakeLevelRenderer.class));
  var renderer=bare(GameRenderer.class);var camera=new Camera();set(Camera.class,camera,"position",new net.minecraft.world.phys.Vec3(12,74,18));set(GameRenderer.class,renderer,"mainCamera",camera);set(Minecraft.class,mc,"gameRenderer",renderer);set(Minecraft.class,null,"instance",mc);
  if(lowCeiling)covered.add(new BlockPos(0,66,0));boolean saved=savedStates!=null;var geometry=saved?AnchorGeometry.LEGACY:AnchorGeometry.CUBE_75;int anchorY=saved?3:64;long sun=saved?BlockPos.asLong(13,18,-4):BlockPos.asLong(0,100,0);var profile=new LocalSkyProfile(sun,saved?13.5:0,saved?-3.5:0,saved?30:37.5,16,5600,0,0,true,geometry);var climate=new LocalClimateView(sun,anchorY,0,1,5600,.5,1,.5,-2,0,1);
  if(voidEdge||outsideWater){savedStates=new HashMap<>();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)savedStates.put(BlockPos.asLong(x,64,z),Blocks.WATER.defaultBlockState());}
  if(invisibleWall!=null)for(int z=-1;z<=1;z++)for(int y=64;y<=68;y++)savedStates.put(BlockPos.asLong(2,y,z),invisibleWall);
  if(shortWall!=null)for(int z=-1;z<=1;z++)savedStates.put(BlockPos.asLong(2,65,z),shortWall);
  if(outsideWater)savedStates.put(BlockPos.asLong(2,64,1),Blocks.WATER.defaultBlockState());
  if(uneven){savedStates=new HashMap<>();for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++)for(int y=60;y<=64;y++)savedStates.put(BlockPos.asLong(x,y,z),Blocks.SAND.defaultBlockState());for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){savedStates.put(BlockPos.asLong(x,64,z),Blocks.AIR.defaultBlockState());savedStates.put(BlockPos.asLong(x,63,z),Blocks.WATER.defaultBlockState());}savedStates.put(BlockPos.asLong(0,64,0),Blocks.WATER.defaultBlockState());}
  var surfaceType=Class.forName(WaveRenderer.class.getName()+"$Surface");var constructor=surfaceType.getDeclaredConstructor(LocalSkyProfile.class);constructor.setAccessible(true);var surface=constructor.newInstance(profile);
  if(floatingFilm){var washType=Class.forName(WaveRenderer.class.getName()+"$Wash");var wc=washType.getDeclaredConstructor(double.class,double.class,double.class,int.class,int.class,int.class,int.class);wc.setAccessible(true);var films=Map.of(new BlockPos(2,64,0),wc.newInstance(65+8./9-.001,0d,.125,0xff235f83,0,1,0));set(surfaceType,surface,"lastDesired",films);set(surfaceType,surface,"heightsReady",true);WaveDiagnostics.mode=WaveDiagnostics.Mode.PHYSICS_OFF;}

  @SuppressWarnings("unchecked") var surfaces=(Map<Long,Object>)get(WaveRenderer.class,null,"surfaces");surfaces.clear();surfaces.put(sun,surface);
  var xs=(int[])get(surfaceType,surface,"x");var zs=(int[])get(surfaceType,surface,"z");var mask=(int[])get(surfaceType,surface,"mask");var ys=(int[])get(surfaceType,surface,"waterY");var positions=(BlockPos[])get(surfaceType,surface,"positions");var edges=(double[])get(surfaceType,surface,"edges");int index=profile.geometry().index(0)%profile.geometry().horizontalCount();mask[index]=511;xs[index]=zs[index]=0;
  var source=new it.unimi.dsi.fastutil.longs.LongOpenHashSet();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){int i=index*9+(x+1)*3+z+1;ys[i]=uneven&&(x!=0||z!=0)?63:64;positions[i]=new BlockPos(x,ys[i],z);edges[i]=1;source.add(positions[i].asLong());}
  if(saved){Arrays.fill(mask,0);Arrays.fill(positions,null);source.clear();var bounds=new WaveAnchorBounds(geometry,13,anchorY,-4);var phases=(double[])get(surfaceType,surface,"phases");var waves=(WavePhaseCache)get(surfaceType,surface,"waves");for(int tile=0;tile<mask.length;tile++){long key=geometry.keyAtIndex(tile);xs[tile]=(int)Math.floor(profile.centerX()+3*CellKey3D.x(key));zs[tile]=(int)Math.floor(profile.centerZ()+3*CellKey3D.z(key));for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int x=xs[tile]+dx,z=zs[tile]+dz,bit=(dx+1)*3+dz+1,i=tile*9+bit;for(int y=34;y>=-28;y--){var p=new BlockPos(x,y,z);if(bounds.contains(p)&&level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)&&!level.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER)){mask[tile]|=1<<bit;positions[i]=p;ys[i]=y;edges[i]=WaveVisualShape.edgeWeight(bounds,x,z);source.add(p.asLong());waves.phase(x+.5,z+.5,phases,i*3);break;}}}}}
  set(surfaceType,surface,"wet",WaveVisibilityBounds.wet(xs,zs,mask,ys));((BitSet)get(surfaceType,surface,"pendingSurvey")).clear();set(WaveRenderer.class,null,"replaced",source);var active=(it.unimi.dsi.fastutil.longs.LongSet)get(WaveRenderer.class,null,"activeWater");active.clear();active.addAll(source);
  set(LocalSkyController.class,null,"profiles",List.of(profile));set(LocalSkyController.class,null,"climates",Map.of(sun,climate));set(LocalSkyController.class,null,"receivedAt",0L);set(WaveRenderer.class,null,"frustum",null);
  var update=WaveRenderer.class.getDeclaredMethod("update",float.class,boolean.class);update.setAccessible(true);
  var out=java.nio.file.Path.of("build/validation/beta324-coastfix");java.nio.file.Files.createDirectories(out);var csv=new StringBuilder("frame,wash_cells,visible,quads,vertex_bytes\n");var sizes=new HashSet<Integer>();var landSizes=new HashSet<Integer>();int foamFrames=0;int pixelFoamFrames=0;int closedEdgeFrames=0;long[] updateNs=new long[640];long sparseBytes=0,compactBytes=0;
  int water=waterTexture();var lm=MemoryUtil.memAlloc(1024);for(int i=0;i<256;i++)lm.putInt(-1);lm.flip();int light=texture(16,16,lm);MemoryUtil.memFree(lm);RenderSystem.setShaderTexture(0,water);RenderSystem.setShaderTexture(2,light);RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShaderFogStart(1000);RenderSystem.setShaderFogEnd(2000);
  var view=new Matrix4f().lookAt(12,-26,18,0,-35,0,0,1,0);var projection=new Matrix4f().ortho(-15,15,-15,15,.1f,100);var compactOrder=new WaveQuadOrder();
  try(var shader=shader("anchorlib_environment:local_waves",DefaultVertexFormat.PARTICLE);var compact=new VertexBuffer(VertexBuffer.Usage.DYNAMIC)){
   EnvironmentShaders.waves=shader;
   for(int f=0;f<640;f++){if(f==320&&!uneven){var obstacle=new BlockPos(3,65,0);covered.add(obstacle);WaveRenderer.terrainChanged(level,obstacle);}var e=new EnvironmentView(sun,true,1,(saved?576986:0)+f,1,0,0,.5,0,0,0,1,saved?0:1,saved?0:4,-100000);set(LocalSkyController.class,null,"environments",Map.of(sun,e));if(floatingFilm){set(surfaceType,surface,"haveInputs",true);set(surfaceType,surface,"lastTime",(double)f);set(surfaceType,surface,"lastTide",.125*(1+f%10));set(surfaceType,surface,"lastAmp",0d);set(surfaceType,surface,"lastFade",1d);}long verticesBefore=WaveDiagnostics.vertexBytes;int rebuildsBefore=WaveDiagnostics.rebuilds;try{long start=System.nanoTime();update.invoke(null,0f,false);updateNs[f]=System.nanoTime()-start;}catch(Exception failure){System.out.println("SOURCE="+source+" REPLACED="+get(WaveRenderer.class,null,"replaced")+" WASH="+get(surfaceType,surface,"wash")+" MASK="+mask[index]+" INDEX="+index+" SURFACES="+surfaces.size());throw failure;}if(lowCeiling)assertTrue(WaveRenderer.replacesTop(new BlockPos(0,64,0)),"The changing crest must not toggle ownership or rebuild terrain");var wash=(Map<?,?>)get(surfaceType,surface,"wash");var quads=(WaveQuadOrder)get(surfaceType,surface,"quads");boolean visible=(boolean)get(surfaceType,surface,"visible");csv.append(f+","+wash.size()+","+visible+","+quads.count()+","+(WaveDiagnostics.vertexBytes-verticesBefore)+"\n");sizes.add(wash.size());
    var geometryCache=(WaveGeometryCache)get(surfaceType,surface,"cache");var slots=(Map<BlockPos,WaveGeometryCache.Slot>)get(WaveGeometryCache.class,geometryCache,"slots");int land=0,foam=0;
    if(uneven){var columns=new HashSet<Long>();for(var pos:slots.keySet())assertTrue(columns.add(BlockPos.asLong(pos.getX(),0,pos.getZ())),"Overlapping wave surfaces in column "+pos+" at frame "+f);}
    for(var at:slots.entrySet())if(!source.contains(at.getKey().asLong())){land++;if((boolean)get(WaveGeometryCache.Slot.class,at.getValue(),"foam"))foam++;}landSizes.add(land);if(foam>0)foamFrames++;
    if(invisibleWall!=null||shortWall!=null){var slot=slots.get(new BlockPos(1,64,1));assertNotNull(slot);var raw=((ByteBuffer)get(WaveGeometryCache.Slot.class,slot,"buffer")).duplicate().order(ByteOrder.nativeOrder());int bytes=(int)get(WaveGeometryCache.Slot.class,slot,"bytes");double floor=(double)get(WaveGeometryCache.Slot.class,slot,"floor"),top=(double)get(WaveGeometryCache.Slot.class,slot,"top"),coveredTo=shortWall!=null?Math.max(floor,shortWallTop):floor;if(shortWall!=null&&top>coveredTo)exposedCrests++;var intervals=new ArrayList<double[]>();for(int at=0;at<bytes;at+=112){boolean east=true;double lo=1e9,hi=-1e9;for(int v=0;v<4;v++){east&=Math.abs(raw.getFloat(at+v*28)-1.999)<1e-5;double y=raw.getFloat(at+v*28+4)+100;lo=Math.min(lo,y);hi=Math.max(hi,y);}if(east&&hi>lo)intervals.add(new double[]{lo,hi});}intervals.sort(Comparator.comparingDouble(q->q[0]));for(var interval:intervals)if(interval[0]<=coveredTo+1e-5)coveredTo=Math.max(coveredTo,interval[1]);assertTrue(coveredTo>=top-1e-5,"Visual occlusion must retain every uncovered water interval, frame="+f+" floor="+floor+" top="+top+" covered="+coveredTo);}
    if(outsideWater){var slot=slots.get(new BlockPos(1,64,1));assertNotNull(slot);var raw=((ByteBuffer)get(WaveGeometryCache.Slot.class,slot,"buffer")).duplicate().order(ByteOrder.nativeOrder());int bytes=(int)get(WaveGeometryCache.Slot.class,slot,"bytes");double minimum=Double.POSITIVE_INFINITY;for(int at=0;at<bytes;at+=112){boolean east=true;for(int k=0;k<4;k++)east&=Math.abs(raw.getFloat(at+k*28)-1.999)<1e-5;if(east)for(int k=0;k<4;k++)minimum=Math.min(minimum,raw.getFloat(at+k*28+4)+100);}assertEquals(64+8./9,minimum,1e-5,"The boundary wall starts at the neighbouring physical surface, including during wave troughs");}
    var seaSlot=slots.get(new BlockPos(1,64,0));var beachSlot=slots.get(new BlockPos(2,64,0));
    if(!uneven&&seaSlot!=null&&beachSlot!=null){double floor=(double)get(WaveGeometryCache.Slot.class,seaSlot,"floor"),neighborTop=(double)get(WaveGeometryCache.Slot.class,beachSlot,"top");assertEquals(Math.max(floor,neighborTop),(double)get(WaveGeometryCache.Slot.class,seaSlot,"d"),"Shared side must begin at the adjacent beach water surface, without an internal hanging wall");}
    if(floatingFilm){var edgeSlot=slots.get(new BlockPos(1,64,0));assertNotNull(edgeSlot);var raw=((ByteBuffer)get(WaveGeometryCache.Slot.class,edgeSlot,"buffer")).duplicate().order(ByteOrder.nativeOrder());int bytes=(int)get(WaveGeometryCache.Slot.class,edgeSlot,"bytes");double bottom=(double)get(WaveGeometryCache.Slot.class,edgeSlot,"floor"),top=(double)get(WaveGeometryCache.Slot.class,edgeSlot,"top");var intervals=new ArrayList<double[]>();for(int at=0;at<bytes;at+=112){boolean east=true;double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;for(int k=0;k<4;k++){east&=Math.abs(raw.getFloat(at+k*28)-1.999)<1e-5;double y=raw.getFloat(at+k*28+4)+100;lo=Math.min(lo,y);hi=Math.max(hi,y);}if(east&&hi>lo+1e-5)intervals.add(new double[]{lo,hi});}intervals.sort(Comparator.comparingDouble(q->q[0]));double coveredTo=bottom;for(var interval:intervals)if(interval[0]<=coveredTo+1e-5)coveredTo=Math.max(coveredTo,interval[1]);boolean side=coveredTo>=Math.min(top,65+8./9-.001)-1e-5;assertTrue(side,"Missing exposed east side below a floating film at thickness="+(top-bottom)+" frame="+f);}
    if(voidEdge&&shortWall==null){var corner=slots.get(new BlockPos(1,64,1));if(corner!=null){double expectedBottom=Math.min((double)get(WaveGeometryCache.Slot.class,corner,"top"),Math.min(Math.min((double)get(WaveGeometryCache.Slot.class,corner,"a"),(double)get(WaveGeometryCache.Slot.class,corner,"b")),Math.min((double)get(WaveGeometryCache.Slot.class,corner,"c"),(double)get(WaveGeometryCache.Slot.class,corner,"d"))));assertEquals(65,(double)get(WaveGeometryCache.Slot.class,corner,"floor"),1e-6);var raw=((ByteBuffer)get(WaveGeometryCache.Slot.class,corner,"buffer")).duplicate().order(ByteOrder.nativeOrder());int bytes=(int)get(WaveGeometryCache.Slot.class,corner,"bytes");float minimum=Float.POSITIVE_INFINITY;for(int at=0;at<bytes;at+=28)minimum=Math.min(minimum,raw.getFloat(at+4)+100);assertEquals(expectedBottom,minimum,1e-5,"The animated wall meets the retained vanilla shoulder exactly, including below a floating film");closedEdgeFrames++;}}
    for(var at:slots.entrySet())if((boolean)get(WaveGeometryCache.Slot.class,at.getValue(),"foam")){double floor=(double)get(WaveGeometryCache.Slot.class,at.getValue(),"floor"),top=(double)get(WaveGeometryCache.Slot.class,at.getValue(),"top");assertEquals(.125,top-floor,1e-6,"Foam must have two actual visible pixels, not a subpixel film");}
    if(f>=320&&!uneven)assertFalse(slots.containsKey(new BlockPos(3,64,0)),"Coastal water must be occluded by the newly placed solid block");
    var streamed=(StreamedWaveMesh)get(surfaceType,surface,"sparseMesh");sparseBytes+=WaveDiagnostics.vertexBytes-verticesBefore;
    shader.getUniform("CameraRelative").set(12f,-26f,18f);shader.getUniform("AnchorFraction").set(0f,0f,0f);shader.getUniform("AnchorBlock").set(0,100,0);shader.getUniform("FoamTime").set((float)(f%(Math.PI*2/.045)));
    byte[] expected;
    try(var data=geometryCache.assemble(slots.keySet(),compactOrder,12,-26,18)){
     if(WaveDiagnostics.rebuilds!=rebuildsBefore)compactBytes+=data.vertexBuffer().remaining();compact.bind();compact.upload(data);
    }
    graphics.clear();compact.bind();shader.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);shader.apply();compact.draw();shader.clear();VertexBuffer.unbind();expected=graphics.pixels();
    graphics.clear();streamed.drawWithShader(view,projection,shader,null);assertArrayEquals(expected,graphics.pixels(),"Solid coast pixels at frame "+f);
    if(foam>0){try(var data=geometryCache.assemble(slots.keySet(),compactOrder,12,-26,18)){var raw=data.vertexBuffer().order(ByteOrder.nativeOrder());for(int at=0;at<raw.remaining();at+=28)raw.putShort(at+24,(short)(raw.getShort(at+24)&255));compact.bind();compact.upload(data);}graphics.clear();compact.bind();shader.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);shader.apply();compact.draw();shader.clear();VertexBuffer.unbind();if(!Arrays.equals(expected,graphics.pixels()))pixelFoamFrames++;}
    if(f%8==0)java.nio.file.Files.write(out.resolve((voidEdge?"void-cliff-":uneven?"uneven-coast-":"solid-coast-")+f+".rgba"),expected);
    if(f>8&&!floatingFilm)assertTrue(land>0,"Solid beach must receive visible runup at frame "+f+"; wash candidates="+wash.size());assertFalse(wash.isEmpty(),"Runtime coastal films at "+f);assertTrue(visible);assertTrue(quads.count()>9,"Coastal mesh must extend beyond the water sources");}
   var queries=(FrameWaveQueries)get(WaveRenderer.class,null,"queries");for(int repeat=0;repeat<4;repeat++)update.invoke(null,0f,false);long beforeReads=queries.structuralReads;int beforeRebuilds=WaveDiagnostics.rebuilds;long beforeVertices=WaveDiagnostics.vertexBytes,beforeIndices=WaveDiagnostics.indexBytes;for(int repeat=0;repeat<120;repeat++)update.invoke(null,0f,false);assertEquals(beforeReads,queries.structuralReads,"Unchanged water corner cache must not resample terrain each frame");assertEquals(beforeRebuilds,WaveDiagnostics.rebuilds,"Paused steady scene must reuse the complete mesh");assertEquals(beforeVertices,WaveDiagnostics.vertexBytes,"Paused steady scene must not upload vertices");assertEquals(beforeIndices,WaveDiagnostics.indexBytes,"Paused steady scene must not upload indices");Arrays.sort(updateNs,64,640);System.out.println("COAST_COST scene="+(voidEdge?"void-cliff":uneven?"uneven":"flat")+" update_median_ns="+updateNs[352]+" update_p95_ns="+updateNs[611]+" warm_120_structural_reads="+(queries.structuralReads-beforeReads)+" warm_120_rebuilds="+(WaveDiagnostics.rebuilds-beforeRebuilds)+" extra_corner_cache_bytes="+(profile.geometry().horizontalCount()*9L*(8+32+4+8)+((profile.geometry().horizontalCount()*9L+63)/64)*8));if(voidEdge&&shortWall==null)assertTrue(closedEdgeFrames>600,"Cliff joining geometry must persist throughout the animated sequence");
   System.out.println("SOLID_COAST sparse_vertex_bytes="+sparseBytes+" compact_vertex_bytes="+compactBytes+" foam_frames="+foamFrames+" visible_foam_frames="+pixelFoamFrames+" distinct_land_sizes="+landSizes.size());assertTrue(pixelFoamFrames>20,"Foam must change actual framebuffer pixels");if(!floatingFilm)assertTrue(landSizes.size()>3,"Solid beach must advance/recede");assertTrue(foamFrames>20,"Foam must remain visible during multiple frames");if(!floatingFilm)assertTrue(sizes.size()>3,"Actual renderer must advance/recede, not just animate the ocean");
  }finally{java.nio.file.Files.writeString(out.resolve(voidEdge?"void-cliff-runtime.csv":uneven?"uneven-coast-runtime.csv":saved?"saved-terrain-runtime.csv":"real-renderer-coast.csv"),csv);EnvironmentShaders.waves=null;WaveRenderer.clear();LocalSkyController.clear();covered.clear();savedStates=null;set(Minecraft.class,null,"instance",previous);net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(originalTags);set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",originalHolder);com.mojang.blaze3d.platform.GlStateManager._deleteTexture(water);com.mojang.blaze3d.platform.GlStateManager._deleteTexture(light);RenderSystem.setShaderTexture(0,0);RenderSystem.setShaderTexture(2,0);}
 }
}
