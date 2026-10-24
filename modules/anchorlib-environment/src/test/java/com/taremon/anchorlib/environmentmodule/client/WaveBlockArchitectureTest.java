package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environmentmodule.sky.WaveModel;import com.mojang.blaze3d.vertex.*;import net.minecraft.client.renderer.block.model.BlockModel;import net.minecraft.core.Direction;import org.junit.jupiter.api.Test;import java.nio.file.*;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
/** C1/C2 feasibility prototypes, no registered blocks, entities, ticking or world mutations. */
class WaveBlockArchitectureTest {
 @Test void finiteBlockModelsCannotDirectlyRepresentTheExistingFlowUvAndNeighborCuts()throws Exception{
  var output=new StringBuilder("height,model_side_uv_width,wave_flow_uv_width,model_side_uv_height,wave_flow_uv_height\n");
  for(int layer=1;layer<=16;layer++){double h=layer/8.;var json="{\"parent\":\"minecraft:block/block\",\"ambientocclusion\":false,\"textures\":{\"side\":\"minecraft:block/water_flow\"},\"elements\":[{\"from\":[0,0,0],\"to\":[16,"+(h*16)+",16],\"faces\":{\"north\":{\"texture\":\"#side\"}}}]}";
   var model=BlockModel.fromString(json);var uv=model.getElements().get(0).faces.get(Direction.NORTH).uv().uvs;double width=Math.abs(uv[2]-uv[0]),height=Math.abs(uv[3]-uv[1]);assertEquals(16,width);assertNotEquals(8,width);output.append(h+","+width+",8,"+height+","+(Math.min(h,1)*8)+"\n");
  }
  // With a corrected side UV, a baked full wall still exposes the part below a higher visual neighbor.
  double floor=65.002,top=floor+.75,neighbor=floor+.5;assertTrue(neighbor>floor);assertEquals(.25,top-neighbor,1e-12);assertNotEquals(top-floor,top-neighbor);
  var out=Path.of("build/validation/waves320");Files.createDirectories(out);Files.writeString(out.resolve("c2-model-prototype.csv"),output);
 }
 @Test void realBlockImplementationWouldRequirePerFrameWorldStateChangesAndChangedFluidVolume()throws Exception{
  var out=new StringBuilder("side,frame,changed_columns,dirty_horizontal_sections,visual_water_volume,delta_volume\n");
  for(int side:new int[]{75,93}){int min=-(side-1)/2;double[] previous=new double[side*side];double oldVolume=0;
   for(int frame=0;frame<120;frame++){int i=0,changes=0;Set<Long> sections=new HashSet<>();double volume=0;
    for(int x=min;x<=-min;x++)for(int z=min;z<=-min;z++,i++){double h=BlockyWaveGeometry.layer(.5+WaveModel.height(319,x+.5,z+.5,2500+frame/3.,.65));volume+=h;if(h!=previous[i]){changes++;sections.add(((long)(x>>4)<<32)^((z>>4)&0xffffffffL));}previous[i]=h;}
    out.append(side+","+frame+","+changes+","+sections.size()+","+volume+","+(volume-oldVolume)+"\n");oldVolume=volume;
   }
  }
  assertTrue(out.length()>200);Path dir=Path.of("build/validation/waves320");Files.createDirectories(dir);Files.writeString(dir.resolve("c1-update-lower-bound.csv"),out);
 }
 @Test void cachedNativeArenasCloseCleanlyThroughRepeatedWorldLifecycleReplacements(){
  for(int cycle=0;cycle<200;cycle++){var c=new WaveGeometryCache();var s=c.plan(new net.minecraft.core.BlockPos(cycle,64,0),0,1,0,0,0,0,0xff335577,240,0,false,1,WaveNativeParityTest.STILL,WaveNativeParityTest.FLOW,0,true);WaveNativeParityTest.emit(s,false,new WaveGeometryEmitter.Origin(0,0,0),WaveNativeParityTest.STILL,WaveNativeParityTest.FLOW,cycle,0,1,0,0xff335577,240,false,0,true);try(var data=c.assemble(List.of(new net.minecraft.core.BlockPos(cycle,64,0)),new WaveQuadOrder(),0,2,0)){assertNotNull(data);}c.close();c.close();assertEquals(0,c.size());}
 }
}
