package com.taremon.shores.test;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.EnvironmentContent;
import com.taremon.anchorlib.environmentmodule.client.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.*;
import java.util.EnumSet;

@GameTestHolder("taremon_ocean322_qa") @PrefixGameTestTemplate(false)
public final class ArtificialOcean322GameTests {
 @GameTest(template="empty",templateNamespace="taremon_ocean322_qa",timeoutTicks=80)
 public static void rawVoidWaterUsesActualSurfaceDespiteStaleHeightmap(GameTestHelper h){
  var l=h.getLevel();var at=new BlockPos(72000,120,72000);var chunk=l.getChunkAt(at);
  var biome=l.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
  chunk.fillBiomesFromNoise((x,y,z,sampler)->biome,null);
  for(int y=l.getMinBuildHeight();y<l.getMaxBuildHeight();y++)chunk.setBlockState(at.atY(y),Blocks.AIR.defaultBlockState(),false);
  Heightmap.primeHeightmaps(chunk,EnumSet.of(Heightmap.Types.MOTION_BLOCKING));
  int old=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,at.getX()&15,at.getZ()&15);
  for(int y=116;y<=120;y++)chunk.getSection(chunk.getSectionIndex(y)).setBlockState(at.getX()&15,y&15,at.getZ()&15,Blocks.WATER.defaultBlockState());
  h.assertTrue(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,at.getX()&15,at.getZ()&15)==old&&chunk.getFluidState(at.atY(old)).isEmpty(),"old renderer misses raw edited void water");
  var bounds=new WaveAnchorBounds(AnchorGeometry.CUBE_75,at.getX(),120,at.getZ());
  h.assertTrue(WaveSurfaceLocator.find(chunk,bounds,at.getX(),at.getZ())==120,"actual artificial surface found in void biome");
  var ocean=l.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.OCEAN);
  chunk.fillBiomesFromNoise((x,y,z,sampler)->ocean,null);
  h.assertTrue(WaveSurfaceLocator.find(chunk,bounds,at.getX(),at.getZ())==120,"same surface in ocean biome without terrain changes");
  Heightmap.primeHeightmaps(chunk,EnumSet.of(Heightmap.Types.MOTION_BLOCKING));
  h.assertTrue(WaveSurfaceLocator.find(chunk,bounds,at.getX(),at.getZ())==120,"normal heightmap fast path matches fallback");h.succeed();
 }

 @GameTest(template="empty",templateNamespace="taremon_ocean322_qa",timeoutTicks=80)
 public static void sunMoonAndTideActivateInVoidBiomeFromExistingAnchorClock(GameTestHelper h){
  var l=h.getLevel();var pos=new BlockPos(72032,120,72000);var chunk=l.getChunkAt(pos);
  var biome=l.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);chunk.fillBiomesFromNoise((x,y,z,sampler)->biome,null);
  var a=EcosystemData.get(l).add(pos,new AnchorGeometry(AnchorShape.CUBE,3,1));h.assertTrue(a!=null,"isolated Anchor");a.simulationRate(0);
  var sunPos=pos.above(3);l.setBlock(sunPos,EnvironmentContent.LOCAL_SUN.get().defaultBlockState(),2);
  var sun=(LocalSunBlockEntity)l.getBlockEntity(sunPos);sun.initialize();sun.modules().setItem(0,new ItemStack(EnvironmentContent.TIDAL_MOON.get()));sun.modules().setChanged();a.synchronizeSolar(l);
  var data=LocalSunData.get(l);var profile=data.forAnchor(l,a);var orbit=data.orbital(sunPos.asLong());
  h.assertTrue(profile!=null&&a.solar()!=null&&profile.anchorBound()&&orbit.installed,"void biome supports sun binding and moon installation");
  long day=l.getDayTime();double now=a.clock.now();h.assertTrue(orbit.fade(now+OrbitalState.FADE_TICKS)==1,"moon activation depends on Anchor time, never biome");
  var view=new EnvironmentView(sunPos.asLong(),true,1,now+200,1,0,0,.5,0,0,0);
  h.assertTrue(view.waveAmplitude(0)>0&&view.tide(0)>=0&&view.tide(0)<=1&&l.getDayTime()==day,"existing tides and waves available without changing vanilla time");
  l.setBlock(sunPos,Blocks.AIR.defaultBlockState(),2);EcosystemData.get(l).remove(l,pos);h.succeed();
 }
}
