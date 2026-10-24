package com.taremon.anchorlib.environmentmodule.ocean;
import com.taremon.anchorlib.environment.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.*;import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class OceanNetworkTest {
 @Test void codecRetainsOwnedSnapshotAndMeasuresRealPayloads()throws Exception{
  var csv=new StringBuilder("side,full_topology,samples,bytes\n");
  for(int side:new int[]{63,75,93})for(boolean full:new boolean[]{false,true}){
   var g=new AnchorGeometry(AnchorShape.CUBE,3,(side/3-1)/2);int[] masks=full?new int[g.cellCount()]:new int[0];Arrays.fill(masks,0x7ffffff);var samples=new ArrayList<OceanNetwork.Sample>();for(int i=0;i<729;i++)samples.add(new OceanNetwork.Sample(i,0x7ffffff,.01f,-.02f,.03f,.5f,.6f));
   var p=new OceanNetwork.Frame("minecraft:overworld",BlockPos.ZERO,123,g,2400,3,7,masks,samples);if(full)masks[0]=0;samples.clear();assertEquals(729,p.samples().size());if(full)assertEquals(0x7ffffff,p.tidal()[0]);
   var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{OceanNetwork.Frame.CODEC.encode(b,p);int bytes=b.readableBytes();var copy=OceanNetwork.Frame.CODEC.decode(b);assertEquals(p.dimension(),copy.dimension());assertEquals(p.geometry(),copy.geometry());assertEquals(p.units(),copy.units());assertEquals(p.speed(),copy.speed());assertEquals(p.samples(),copy.samples());assertArrayEquals(p.tidal(),copy.tidal());assertEquals(0,b.readableBytes());csv.append(side+","+full+",729,"+bytes+"\n");}finally{b.release();}
  }var dir=Path.of("build/validation/beta325");Files.createDirectories(dir);Files.writeString(dir.resolve("network-bytes.csv"),csv);
 }
 @Test void codecRejectsInvalidTopologySizeAndExcessSamples(){
  var g=AnchorGeometry.CUBE_75;
  var packets=List.of(new OceanNetwork.Frame("minecraft:overworld",BlockPos.ZERO,0,g,0,1,0,new int[1],List.of()),new OceanNetwork.Frame("minecraft:overworld",BlockPos.ZERO,0,g,0,1,0,new int[0],Collections.nCopies(730,new OceanNetwork.Sample(0,1,0,0,0,.5f,.5f))));
  for(var p:packets){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{OceanNetwork.Frame.CODEC.encode(b,p);assertThrows(IllegalArgumentException.class,()->OceanNetwork.Frame.CODEC.decode(b));}finally{b.release();}}
 }
}
