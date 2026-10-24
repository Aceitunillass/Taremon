package com.taremon.anchorlib.environmentmodule;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.taremon.anchorlib.environment.*;import com.taremon.anchorlib.environmentmodule.field.*;import java.util.*;import java.io.*;import java.nio.file.*;
/** Run unchanged in original and optimized trees; compare raw IEEE-754 fields and work schedule. */
class EnvironmentParityTraceTest {
 static class Sampler implements CellSampler {
  long world;boolean heat,unloaded;public boolean loaded(long k){return !(unloaded&&CellKey3D.x(k)>0);}
  public CellSources scan(long k){int y=CellKey3D.y(k);return new CellSources(y<0?1:.15,heat&&CellKey3D.x(k)==0&&CellKey3D.z(k)==0?.7:0,y>0?.2:0,y<0?1:0,y>=0);}
  public long worldTick(){return world;}public boolean raining(){return world>500&&world<600;}public double surface(long k){return 101;}
  public FlowClimate flowClimate(){return new FlowClimate(1,.2,.04,.01,.8,0,.05);}
 }
 @Test void recordExactFieldValuesAndLatencyAcrossChangesPauseAndRates()throws Exception {
  var output=new ByteArrayOutputStream();try(var trace=new DataOutputStream(output)){
   for(int rate:new int[]{1,2,4,6}){var s=new Sampler();var g=new MarineCellGrid(new GridScope("test:w",new UUID(0,rate)),0,96,0,AnchorGeometry.CUBE_93);var e=new MarineEnvironment(g,s);var keys=new ArrayList<Long>();
    for(int x=-3;x<=3;x++)for(int y=-3;y<=3;y++)for(int z=-3;z<=3;z++){long k=CellKey3D.pack(x,y,z);keys.add(k);s.world++;e.cell(k);e.depth(k,true);}
    for(int tick=0;tick<1200;tick++){s.world++;if(tick==200){s.heat=true;e.invalidateBlock(0,96,0);}if(tick==350)for(int y=-3;y<=3;y++)e.cell(CellKey3D.pack(4,y,0));if(tick==700){s.unloaded=true;e.invalidateChunk(0,0);}if(tick==800){s.unloaded=false;e.invalidateChunk(0,0);}long units=(tick<900?tick:tick<950?899:tick-50)*(long)rate;e.tick(units);assertTrue(e.scansThisTick()<=48);assertTrue(e.scansThisTick()+e.processedThisTick()<=160);
     trace.writeInt(rate);trace.writeInt(tick);trace.writeInt(e.scansThisTick());trace.writeInt(e.processedThisTick());trace.writeLong(e.completedCycles());trace.writeInt(e.known());trace.writeLong(e.revision());
     for(int index=0;index<keys.size();index+=17){long k=keys.get(index);var c=e.cached(k);trace.writeBoolean(c.known());trace.writeDouble(c.temperature().value());trace.writeDouble(c.moisture().value());for(int axis=0;axis<3;axis++){trace.writeDouble(c.flowComponent(axis,true));trace.writeDouble(c.flowComponent(axis,false));}trace.writeDouble(e.cachedDepth(k).value());}
    }
   }
  }var dest=Path.of("build/validation/environment-parity-trace.bin");Files.createDirectories(dest.getParent());Files.write(dest,output.toByteArray());System.out.println("PARITY_TRACE bytes="+output.size());
 }
}
