package com.taremon.shores.test;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.overlay.*;
import com.taremon.anchorlib.environment.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_beta_qa") @PrefixGameTestTemplate(false)
public final class CurrentOverlayGameTests {
 @GameTest(batch="beta",template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=40)
 public static void actualAirWaterAndLandCellsReachOneVectorSnapshotAndTemperaturePalette(GameTestHelper h)throws Exception{
  var level=h.getLevel();var data=EcosystemData.get(level);var a=data.add(h.absolutePos(new BlockPos(32,32,32)),com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.simulationRate(0);Ocean325GameTests.installMoon(h,a);var env=a.environment(level);long[] keys={CellKey3D.pack(-2,0,0),CellKey3D.pack(0,0,0),CellKey3D.pack(2,0,0)};var layout=env.grid().layout();
  for(int i=0;i<3;i++)for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++)level.setBlock(new BlockPos((int)layout.minX(keys[i])+x,(int)layout.minY(keys[i])+y,(int)layout.minZ(keys[i])+z),(i==0?Blocks.AIR:i==1?Blocks.WATER:Blocks.STONE).defaultBlockState(),3);
  env.debugBudget();for(long key:keys)env.cell(key);var field=com.taremon.anchorlib.environmentmodule.field.MarineEnvironment.Cell.class.getDeclaredField("values");field.setAccessible(true);
  for(int i=0;i<3;i++){var cell=env.cached(keys[i]);h.assertTrue(cell.known(),"Real substrate survey available");var values=(double[])field.get(cell);for(int buffer=0;buffer<2;buffer++){values[buffer*8+1]=.4998+i*.0002;values[buffer*8+2]=.15;values[buffer*8+3]=-.05;values[buffer*8+4]=.03;values[buffer*8+5]=-.25;values[buffer*8+6]=.04;values[buffer*8+7]=.12;}}
  var context=new ShoreOverlays.Context(level,a);var metric=(VectorMetric<ShoreOverlays.Context>)ShoreOverlays.REGISTRY.metric("currents");var air=metric.provider().sample(context,keys[0]);var water=metric.provider().sample(context,keys[1]);h.assertTrue(air.available()&&air.x()==.15&&air.y()==-.05&&air.z()==.03,"AIR uses real air XYZ");h.assertTrue(water.available()&&water.x()==-.25&&water.y()==.04&&water.z()==.12,"WATER uses real ocean XYZ, not wind");h.assertTrue(!metric.provider().sample(context,keys[2]).available(),"Solid land excluded");
  var session=new OverlaySubscription<>(ShoreOverlays.REGISTRY);session.select(new OverlaySelection("taremon_shores","currents",""));var packet=session.snapshot(context,ShoreOverlays.CELLS,true,i->true,k->true,a.id,"test:dimension",a.pos.getX(),a.pos.getY(),a.pos.getZ());var client=new ClientOverlayCache(ShoreOverlays.REGISTRY);client.context(a.id,"test:dimension");client.select(new OverlaySelection("taremon_shores","currents",""));h.assertTrue(client.receive(packet),"Unified real snapshot accepted");for(int i=0;i<2;i++){int index=MarineCellGrid.index(keys[i]);h.assertTrue(Math.abs(client.vectors().temperature(index)-env.cached(keys[i]).temperature().value())<1./65535,"Real temperature survives vector payload");}OverlayCubes.visit(client,(x,y,z,size,color,faces)->h.fail("Current overlay must not generate cubes"));
  session.select(new OverlaySelection("taremon_shores","temperature",""));client.select(session.selection());h.assertTrue(client.receive(session.snapshot(context,ShoreOverlays.CELLS,true,i->true,k->true,a.id,"test:dimension",a.pos.getX(),a.pos.getY(),a.pos.getZ())),"Switch back to scalar works");h.assertTrue(client.scalar().bits()==16&&client.scalar().value(MarineCellGrid.index(keys[0]))!=client.scalar().value(MarineCellGrid.index(keys[1])),"Sub-byte temperature differences survive actual scalar snapshot");h.assertTrue(metric.gradient().color(.49)!=ShoreOverlays.temperaturePalette().color(.5),"Neutral does not wash nearby temperature changes to white");
  for(int i=0;i<3;i++)for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++)level.setBlock(new BlockPos((int)layout.minX(keys[i])+x,(int)layout.minY(keys[i])+y,(int)layout.minZ(keys[i])+z),Blocks.AIR.defaultBlockState(),3);data.remove(level,a.pos);Ocean325GameTests.removeMoonFixture(h,a);h.succeed();
 }
}
