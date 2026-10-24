package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environmentmodule.EnvironmentContent;
import com.taremon.anchorlib.environment.AnchorGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_barrier3262_qa") @PrefixGameTestTemplate(false)
public final class Barrier3262GameTests {
 @GameTest(template="empty",templateNamespace="taremon_barrier3262_qa",timeoutTicks=100)
 public static void nativeLightCollisionAndWater(GameTestHelper h){
  var l=h.getLevel();var center=h.absolutePos(new BlockPos(8,16,8));var s=ShoreContent.BLACK_LIGHT_BARRIER.get().defaultBlockState();
  for(int x=-3;x<=3;x++)for(int y=-3;y<=3;y++)for(int z=-3;z<=3;z++)if(Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))==3)l.setBlock(center.offset(x,y,z),s,3);
  var p=center.east(3);h.assertTrue(s.getLightBlock(l,p)==15&&!s.propagatesSkylightDown(l,p),"Native light opacity 15");
  h.assertTrue(!s.canOcclude()&&s.getRenderShape()==RenderShape.INVISIBLE&&!s.getCollisionShape(l,p).isEmpty()&&s.getCollisionShape(l,p).bounds().getXsize()==1,"Invisible full cube collision");
  h.assertTrue(s.getDestroySpeed(l,p)<0&&s.getBlock().getExplosionResistance()>=3600000,"Unbreakable barrier properties");
  h.assertTrue(s.getFluidState().isEmpty()&&!s.canBeReplaced()&&s.isFaceSturdy(l,p,net.minecraft.core.Direction.WEST),"No waterlogging, full fluid obstacle");
  l.setBlock(center.west(4),Blocks.SEA_LANTERN.defaultBlockState(),3);l.setBlock(center.east(4),Blocks.WATER.defaultBlockState(),3);
  h.runAfterDelay(30,()->{h.assertTrue(l.getBrightness(LightLayer.SKY,center)==0&&l.getBrightness(LightLayer.BLOCK,center)==0,"Actual sky and artificial light cannot enter sealed barrier cube");h.assertTrue(l.getBlockState(center.east(2)).getFluidState().isEmpty(),"Outside water cannot penetrate wall");h.succeed();});
 }
 @GameTest(template="empty",templateNamespace="taremon_barrier3262_qa",timeoutTicks=80)
 public static void effectiveLightKeepsInternalSunAndInvalidatesRays(GameTestHelper h){
  var l=h.getLevel();var p=h.absolutePos(new BlockPos(32,24,32));var a=EcosystemData.get(l).add(p,AnchorGeometry.LEGACY);h.assertTrue(a!=null,"Actual Anchor");a.simulationRate(0);
  var sunPos=p.offset(6,6,0);l.setBlock(sunPos,EnvironmentContent.LOCAL_SUN.get().defaultBlockState(),3);var sun=(LocalSunBlockEntity)l.getBlockEntity(sunPos);sun.initialize();a.synchronizeSolar(l);a.clock.restore(0,sun.profile().localDayLengthTicks());
  var grid=a.grid(l.dimension().location().toString());long key=grid.cellAt(p.getX()+.5,p.getY()+.5,p.getZ()+.5);var layout=grid.layout();var target=BlockPos.containing(layout.minX(key)+1.5,layout.centerY(key),layout.minZ(key)+1.5);
  var sampler=new WorldCellSampler(l,a);var barrier=ShoreContent.BLACK_LIGHT_BARRIER.get().defaultBlockState();var roof=target.above(10);l.setBlock(roof,barrier,3);
  h.assertTrue(l.getBlockState(roof).is(ShoreContent.BLACK_LIGHT_BARRIER.get()),"Roof really placed: "+l.getBlockState(roof));h.assertTrue(BarrierLightTrace.ceiling(l,target),"Direct ceiling trace: "+target+" roof "+roof);var local=sampler.scan(key);h.assertTrue(sampler.lightExposure(key,local)==1,"Sun inside laboratory stays exposed despite opaque exterior ceiling");
  h.assertTrue(sampler.externalLightExposure(key)==0,"Exterior Effective Light blocked without local source");
  var wall=BlockPos.containing((sunPos.getX()+target.getX())/2.,(sunPos.getY()+target.getY())/2.,(sunPos.getZ()+target.getZ())/2.);
  for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)l.setBlock(wall.offset(x,y,z),barrier,3);
  h.assertTrue(sampler.lightExposure(key,local)==0,"Barrier between Sun and cell blocks Effective Light immediately");
  for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)l.setBlock(wall.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
  h.assertTrue(sampler.lightExposure(key,local)==1,"Removing wall invalidates cached rays without delay");
  h.assertTrue(a.environment(l).light(key,false).value()>0,"Actual Effective Light pipeline receives interior Sun");
  l.setBlock(sunPos,Blocks.AIR.defaultBlockState(),3);l.setBlock(roof,Blocks.AIR.defaultBlockState(),3);EcosystemData.get(l).remove(l,p);h.succeed();
 }
}
