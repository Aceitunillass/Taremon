package com.taremon.shores.client;
import com.taremon.anchorlib.environment.*;
import com.taremon.shores.biology.BiologyNetwork;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class WaterTintCacheTest {
 @Test void intermediateNetworkStatesAreNeverMemoized(){var c=WaterTintCache.current();c.put(1,2,3);assertTrue(c.contains(1,2));WaterTintCache.beginUpdate();try{assertFalse(c.contains(1,2));var updating=WaterTintCache.current();updating.put(1,2,4);assertFalse(updating.contains(1,2));}finally{WaterTintCache.endUpdate();}var fresh=WaterTintCache.current();fresh.put(1,2,5);assertEquals(5,fresh.get(1));}

 static BiologyNetwork.Cell cell(int index,float salinity,int mask){return new BiologyNetwork.Cell(index,1,mask,0,salinity,1,1,1,1,1,1,1,1,List.of()).inGeometry(AnchorGeometry.CUBE_75);}
 static long allocated(){var bean=java.lang.management.ManagementFactory.getThreadMXBean();return bean instanceof com.sun.management.ThreadMXBean t?t.getThreadAllocatedBytes(Thread.currentThread().threadId()):-1;}
 @Test void memoizedTintMatchesActualSpatialInterpolationAndInvalidatesWithoutQuantization()throws Exception{
  net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
  var id=UUID.randomUUID();var view=new BiologyClient.View();view.header=new BiologyNetwork.Snapshot(id,"test:dimension",103,80,-207,0,1,true,false,List.of(),List.of(),AnchorGeometry.CUBE_75);var random=new Random(324);
  for(int x=-6;x<=6;x++)for(int y=-4;y<=4;y++)for(int z=-6;z<=6;z++){int index=AnchorGeometry.CUBE_75.index(CellKey3D.pack(x,y,z));view.cells.put(index,cell(index,random.nextFloat(),511));}BiologyClient.VIEWS.put(id,view);WaterTintCache.invalidate();
  var positions=new ArrayList<BlockPos>();for(int x=-15;x<=15;x++)for(int z=-15;z<=15;z++)positions.add(new BlockPos(103+x,80,-207+z));var csv=new StringBuilder("pass,baseline_ns,cached_ns,baseline_allocated,cached_allocated,lookups\n");
  try{
   for(int pass=0;pass<36;pass++){long before=allocated(),start=System.nanoTime();int expected=0;for(var p:positions)expected^=BiologyClient.computeWaterTint(p,0x234567);long old=System.nanoTime()-start,oldAllocated=allocated()-before;before=allocated();start=System.nanoTime();int actual=0;for(var p:positions)actual^=BiologyClient.waterTint(p,0x234567);long now=System.nanoTime()-start,newAllocated=allocated()-before;assertEquals(expected,actual);for(var p:positions)assertEquals(BiologyClient.computeWaterTint(p,0x234567),BiologyClient.waterTint(p,0x234567));csv.append(pass+","+old+","+now+","+oldAllocated+","+newAllocated+","+positions.size()+"\n");}
   var p=positions.getFirst();assertEquals(BiologyClient.computeWaterTint(p,0x778899),BiologyClient.waterTint(p,0x778899));int index=AnchorGeometry.CUBE_75.index(CellKey3D.pack(0,0,0));view.cells.put(index,cell(index,Math.nextUp(.5f),0));WaterTintCache.invalidate();assertFalse(WaterTintCache.current().contains(p.asLong(),0x778899));for(var q:positions)assertEquals(BiologyClient.computeWaterTint(q,0x234567),BiologyClient.waterTint(q,0x234567));
   for(int n=0;n<40000;n++)WaterTintCache.current().put(n,0,n);assertTrue(WaterTintCache.current().size()<=16384);
  }finally{BiologyClient.VIEWS.remove(id);WaterTintCache.invalidate();}
  var out=Path.of("build/validation/beta324");Files.createDirectories(out);Files.writeString(out.resolve("tint-cpu-raw.csv"),csv);
 }
}
