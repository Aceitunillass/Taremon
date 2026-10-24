package com.taremon.shores.biology;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.environmentmodule.field.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
/** Bounded emergence queries through actual granular substrate; never through rock/unloaded chunks. */
public final class BuriedHatching {
 private BuriedHatching(){}
 public static boolean granular(ServerLevel level,BlockPos p) {
  return level.hasChunkAt(p)&&(SubstrateLookup.mask(level.getBlockState(p))&SubstrateTraits.GRANULAR.bit)!=0;
 }
 public static BlockPos waterOutlet(ServerLevel level,EcosystemData.Anchor anchor,BlockPos egg) {
  if(anchor==null||!granular(level,egg))return null;
  for(var direction:Direction.values())for(int step=1;step<=3;step++) {
   var p=egg.relative(direction,step);
   if(!anchor.contains(p.getX()+.5,p.getY()+.5,p.getZ()+.5)||!level.hasChunkAt(p))break;
   if(level.getFluidState(p).is(FluidTags.WATER)&&level.getBlockState(p).getCollisionShape(level,p).isEmpty())return p;
   if(!granular(level,p))break;
  }
  return null;
 }
}
