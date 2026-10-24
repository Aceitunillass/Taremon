package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import org.junit.jupiter.api.Test;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SparseWaveParityTest {
 static void equal(MeshData a,MeshData b){assertEquals(a==null,b==null);if(a==null)return;assertEquals(a.drawState().indexCount(),b.drawState().indexCount());var av=a.vertexBuffer().order(ByteOrder.nativeOrder());var bv=b.vertexBuffer().order(ByteOrder.nativeOrder());var ai=a.indexBuffer().order(ByteOrder.nativeOrder());var bi=b.indexBuffer().order(ByteOrder.nativeOrder());
  for(int n=0;n<a.drawState().indexCount();n++){int x=CloudAnimationParityTest.index(ai,n,a.drawState().indexType())*28,y=CloudAnimationParityTest.index(bi,n,b.drawState().indexType())*28;assertEquals(av.getLong(x),bv.getLong(y));assertEquals(av.getLong(x+8),bv.getLong(y+8));assertEquals(av.getLong(x+16),bv.getLong(y+16));assertEquals(av.getInt(x+24),bv.getInt(y+24));}
 }
 @Test void sparseAddressesPreservePackedGeometryAndTransparentOrderingAcrossAnimatedLayouts()throws Exception{
  var out=Path.of("build/validation/beta324");Files.createDirectories(out);var csv=new StringBuilder("side,layout,dt,frame,baseline_ns,new_ns,baseline_allocated,new_allocated,baseline_vertex_bytes,copied_vertex_bytes,index_bytes,arena_bytes,changed,reused\n");long comparisons=0;
  for(int side:new int[]{75,93})for(String layout:List.of("ocean","small_pool","island","fragmented","covered_cavity","coast_foam"))for(double dt:new double[]{1./3,2,0})try(var old=new WavePipelineBenchmarkTest.Fixture(side,layout,true);var fast=new WavePipelineBenchmarkTest.Fixture(side,layout,true)){
   for(int f=0;f<96;f++){double time=2500+f*dt,amp=f<48?.25:.65,tide=.5;float ex=dt==0?0:f%3==0?side+12:0,ey=dt==0?-44:f%4==0?-44:6,ez=dt==0?23:f%5==0?-side:23;
    long allocated=WavePipelineBenchmarkTest.allocated(),start=System.nanoTime();var a=old.frame(time,amp,tide,true,ex,ey,ez);long oldNs=System.nanoTime()-start,oldAlloc=WavePipelineBenchmarkTest.allocated()-allocated;allocated=WavePipelineBenchmarkTest.allocated();start=System.nanoTime();var b=fast.frame(time,amp,tide,true,ex,ey,ez,true);long newNs=System.nanoTime()-start,newAlloc=WavePipelineBenchmarkTest.allocated()-allocated;
    try(a;b){equal(a,b);if(a!=null)comparisons+=a.drawState().indexCount();csv.append(side+","+layout+","+dt+","+f+","+oldNs+","+newNs+","+oldAlloc+","+newAlloc+","+(a==null?0:a.vertexBuffer().remaining())+","+(b==null?0:fast.cache.sparseArena().copiedBytes)+","+(b==null?0:b.indexBuffer().remaining())+","+fast.cache.sparseArena().usedBytes()+","+fast.cache.regenerated+","+fast.cache.reused+"\n");
     if(side==75&&layout.equals("coast_foam")&&dt<1&&dt>0&&f>=24&&f<40&&a!=null){String name="wave-"+(f-24);Files.write(out.resolve(name+"-reference.bin"),WaveNativeParityTest.bytes(a.vertexBuffer()));Files.write(out.resolve(name+"-reference-indices.bin"),WaveNativeParityTest.bytes(a.indexBuffer()));Files.write(out.resolve(name+"-sparse.bin"),WaveNativeParityTest.bytes(b.vertexBuffer()));Files.write(out.resolve(name+"-indices.bin"),WaveNativeParityTest.bytes(b.indexBuffer()));Files.writeString(out.resolve(name+".json"),"{\"reference_index_bytes\":"+a.drawState().indexType().bytes+",\"index_bytes\":"+b.drawState().indexType().bytes+",\"time\":"+time+"}");}
    }
   }
  }Files.writeString(out.resolve("wave-cpu-raw.csv"),csv);System.out.println("SPARSE_WAVE_INDEXED_VERTEX_PARITY="+comparisons+"; actual wave emitter, stable native byte cache, sparse arena and native sorter; not Minecraft FPS.");
 }
 @Test void removalGrowthAndAddressReuseNeverLeaveOldGeometryInTheIndexStream(){try(var cache=new WaveGeometryCache();var referenceArena=new ByteBufferBuilder(4096);var indices=new ByteBufferBuilder(4096)){
  var keys=new ArrayList<net.minecraft.core.BlockPos>();var sorting=new WaveQuadOrder();
  for(int f=0;f<60;f++){keys.clear();cache.begin();var b=new BufferBuilder(referenceArena,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);for(int n=0;n<12;n++){if((n+f)%4==0)continue;var key=new net.minecraft.core.BlockPos(n,64,0);keys.add(key);double floor=65.002,top=floor+((f+n)%20)/8.;int tint=0xff226688;var slot=cache.plan(key,floor,top,floor,floor,floor,floor,tint,240,15,false,1,WaveNativeParityTest.STILL,WaveNativeParityTest.FLOW,f,true);WaveNativeParityTest.emit(b,true,new WaveGeometryEmitter.Origin(0,0,0),WaveNativeParityTest.STILL,WaveNativeParityTest.FLOW,n,floor,top,0,tint,240,false,f,true);if(slot.changed)WaveNativeParityTest.emit(slot,false,new WaveGeometryEmitter.Origin(0,0,0),WaveNativeParityTest.STILL,WaveNativeParityTest.FLOW,n,floor,top,0,tint,240,false,f,true);}
   try(var a=b.build();var sparse=WavePipelineBenchmarkTest.sparseData(cache,sorting,2,66,3)){var order=new com.taremon.anchorlib.overlay.client.StableQuadOrder();order.camera(2,66,3);a.sortQuads(indices,order);equal(a,sparse);assertEquals(keys.size(),cache.sparseArena().size());}
  }
 }}
}
