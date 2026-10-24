package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.nio.*;import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.environmentmodule.client.CoastalGroundRegressionTest.*;
/** Exercise Minecraft's real liquid tessellator, not a hand-built approximation of its vertex order. */
class VanillaWater018R1Test {
 @Test void realTessellatorPreservesEveryExposedSideAndTheBottom()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var tags=net.minecraft.core.registries.BuiltInRegistries.FLUID.getTags().collect(java.util.stream.Collectors.toMap(p->p.getFirst(),p->p.getSecond().stream().toList()));
  var oldHolder=get(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder");var oldCache=get(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"textureLookup");var oldMissing=get(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"missingSprite");var previous=Minecraft.getInstance();
  var mc=bare(FakeMinecraft.class);mc.level=bare(FakeLevel.class);set(Minecraft.class,null,"instance",mc);lights=bare(LevelLightEngine.class);
  net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(Map.of(net.minecraft.tags.FluidTags.WATER,List.of(net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder(),net.minecraft.world.level.material.Fluids.FLOWING_WATER.builtInRegistryHolder())));
  set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",Holder.direct(new net.neoforged.neoforge.fluids.FluidType(net.neoforged.neoforge.fluids.FluidType.Properties.create())));
  var contents=bare(SpriteContents.class);set(SpriteContents.class,contents,"name",ResourceLocation.withDefaultNamespace("block/water_flow"));set(SpriteContents.class,contents,"width",16);set(SpriteContents.class,contents,"height",16);sprite=bare(TextureAtlasSprite.class);set(TextureAtlasSprite.class,sprite,"contents",contents);set(TextureAtlasSprite.class,sprite,"u0",0f);set(TextureAtlasSprite.class,sprite,"u1",1f);set(TextureAtlasSprite.class,sprite,"v0",0f);set(TextureAtlasSprite.class,sprite,"v1",1f);
  set(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"missingSprite",sprite);set(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"textureLookup",new java.util.HashMap<>());
  savedStates=new HashMap<>();savedStates.put(BlockPos.asLong(0,64,0),Blocks.WATER.defaultBlockState());
  try(var arena=new ByteBufferBuilder(16384)){
   var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.BLOCK);new LiquidBlockRenderer().tesselate(mc.level,new BlockPos(0,64,0),WaveFluidVertices.wrap(b,64,0),Blocks.WATER.defaultBlockState(),Blocks.WATER.defaultBlockState().getFluidState());
   try(var mesh=b.build()){assertEquals(36,mesh.drawState().vertexCount(),"Four double-sided walls and one bottom must survive removal of both top faces");var data=mesh.vertexBuffer().order(ByteOrder.nativeOrder());int stride=DefaultVertexFormat.BLOCK.getVertexSize(),tops=0;for(int i=0;i<36;i++){float y=data.getFloat(i*stride+4);if(y>.01f){assertEquals(1,y,1e-6);assertEquals(0,data.getFloat(i*stride+20),1e-6);tops++;}}assertEquals(16,tops);}
  }finally{WaveFluidVertices.finish();savedStates=null;set(Minecraft.class,null,"instance",previous);net.minecraft.core.registries.BuiltInRegistries.FLUID.bindTags(tags);set(net.neoforged.neoforge.registries.DeferredHolder.class,net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE,"holder",oldHolder);set(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"textureLookup",oldCache);set(net.neoforged.neoforge.client.textures.FluidSpriteCache.class,null,"missingSprite",oldMissing);}
 }
}
