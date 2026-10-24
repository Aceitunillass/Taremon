package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;import com.taremon.anchorlib.environment.AnchorGeometry;import com.taremon.anchorlib.environmentmodule.sky.WaveModel;import net.minecraft.core.BlockPos;import org.junit.jupiter.api.Test;import java.nio.*;import java.nio.file.*;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
/** Actual wave model/emitter/native sort kernels. No ClientLevel, OpenGL or Minecraft FPS benchmark. */
class WavePipelineBenchmarkTest {
 static final long SEED=new BlockPos(47,96,-48).asLong();
 static final WaveGeometryEmitter.Origin ORIGIN=new WaveGeometryEmitter.Origin(0,96,0);
 static final WaveSprite STILL=new WaveSprite(0,.5f,0,1,false,new Object()),FLOW=new WaveSprite(.5f,1,0,1,true,new Object());
 static final class Tile {final BlockPos key;final int x,z,index;double floor=65.002,top;final double[] low=new double[4];final boolean foam;final int tint,light;Tile(int x,int z,int i,boolean foam){key=new BlockPos(x,64,z);this.x=x;this.z=z;index=i;this.foam=foam;tint=0xff215a79+((x+50)%16)*0x010101;light=240|(240<<16);}}
 static final class Fixture implements AutoCloseable {
  final Map<BlockPos,Tile> tiles=new HashMap<>();final List<BlockPos> keys;final WavePhaseCache phases=new WavePhaseCache(SEED);final double[] phase;final WaveGeometryCache cache=new WaveGeometryCache();final WaveQuadOrder quadOrder=new WaveQuadOrder();final com.taremon.anchorlib.overlay.client.StableQuadOrder originalOrder=new com.taremon.anchorlib.overlay.client.StableQuadOrder();final ByteBufferBuilder arena=new ByteBufferBuilder(65536);boolean initialized;final boolean productionSurfaces;long signature;long field,geometry,sort,bytes;int regenerated,reused,quads;
  Fixture(int side,String layout){this(side,layout,false);}
  Fixture(int side,String layout,boolean productionSurfaces){this.productionSurfaces=productionSurfaces;phase=new double[side*side*3];int min=-(side-1)/2,i=0;for(int x=min;x<=-min;x++)for(int z=min;z<=-min;z++,i++){
   boolean water=switch(layout){case "small_pool"->Math.abs(x)<=7&&Math.abs(z)<=7;case "island"->x*x+z*z>side*side/16;case "fragmented"->Math.floorMod(x,9)!=0&&Math.floorMod(z,7)!=0;case "covered_cavity"->false;default->true;};if(!water)continue;
   boolean foam=layout.equals("coast_foam")&&x==-min;var tile=new Tile(x,z,i,foam);if(productionSurfaces)tile.floor=(64+8/9f)-.001;tiles.put(tile.key,tile);phases.phase(x+.5,z+.5,phase,i*3);
  }keys=new ArrayList<>(tiles.keySet());}
  MeshData frame(double time,double amp,double tide,boolean optimized,float ex,float ey,float ez){return frame(time,amp,tide,optimized,ex,ey,ez,false);}
  MeshData frame(double time,double amp,double tide,boolean optimized,float ex,float ey,float ez,boolean sparse){
   long start=System.nanoTime(),hash=0;for(var tile:tiles.values()){double height=optimized?phases.height(phase,tile.index*3,time,amp):WaveModel.height(SEED,tile.x+.5,tile.z+.5,time,amp);tile.top=tile.floor+(tile.foam?.125:BlockyWaveGeometry.layer(tide+height));hash+=Double.doubleToRawLongBits(tile.top)*0x9e3779b97f4a7c15L;}
   for(var tile:tiles.values())for(int f=0;f<4;f++){int nx=f==2?-1:f==3?1:0,nz=f==0?-1:f==1?1:0;var n=tiles.get(tile.key.offset(nx,0,nz));tile.low[f]=n==null?tile.floor:Math.max(tile.floor,n.top);}
   field=System.nanoTime()-start;geometry=sort=bytes=0;regenerated=reused=0;
   if(initialized&&signature==hash)return null;initialized=true;signature=hash;start=System.nanoTime();
   if(tiles.isEmpty())return null;
   if(optimized){cache.begin();for(var key:keys){var tile=tiles.get(key);var l=tile.low;var slot=cache.plan(key,tile.floor,tile.top,l[0],l[1],l[2],l[3],tile.tint,tile.light,15,tile.foam,1,STILL,FLOW,time,true);if(slot.changed){if(productionSurfaces)emit323(slot,tile,time);else emit(slot,tile,false,time);}}
    long sortingBefore=WaveDiagnostics.sortNs;long sortStart=System.nanoTime();var data=sparse?sparseData(cache,quadOrder,ex,ey,ez):cache.assemble(keys,quadOrder,ex,ey,ez);if(sparse)WaveDiagnostics.sortNs+=System.nanoTime()-sortStart;sort=WaveDiagnostics.sortNs-sortingBefore;geometry=System.nanoTime()-start-sort;regenerated=cache.regenerated;reused=cache.reused;quads=quadOrder.count();bytes=cache.vertexBytes+cache.indexBytes;return data;
   }
   var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);for(var key:keys)emit(b,tiles.get(key),true,time);var data=b.build();geometry=System.nanoTime()-start;start=System.nanoTime();originalOrder.camera(ex,ey,ez);
   // MeshData owns this Result, so its allocator must outlive data until close.
   var ib=new ByteBufferBuilder(65536);data.sortQuads(ib,originalOrder);sort=System.nanoTime()-start;quads=data.drawState().vertexCount()/4;bytes=data.vertexBuffer().remaining()+data.indexBuffer().remaining();return new Owned(data,ib);
  }
  @Override public void close(){cache.close();arena.close();}
 }
 static MeshData sparseData(WaveGeometryCache cache,WaveQuadOrder order,float x,float y,float z){var indices=cache.sparseIndices(order,x,y,z);if(indices==null)return null;return new MeshData(null,new MeshData.DrawState(DefaultVertexFormat.PARTICLE,cache.sparseArena().usedBytes()/28,order.count()*6,VertexFormat.Mode.QUADS,cache.sparseType())){public ByteBuffer vertexBuffer(){return cache.sparseArena().snapshot();}public ByteBuffer indexBuffer(){return indices.duplicate();}public void close(){}};}
 static final class Owned extends MeshData {final MeshData data;final ByteBufferBuilder indices;Owned(MeshData d,ByteBufferBuilder i){super(null,d.drawState());data=d;indices=i;}@Override public ByteBuffer vertexBuffer(){return data.vertexBuffer();}@Override public ByteBuffer indexBuffer(){return data.indexBuffer();}@Override public DrawState drawState(){return data.drawState();}@Override public void close(){data.close();indices.close();}}
 static void emit(VertexConsumer b,Tile tile,boolean reference,double time){float r=WaterVisualMaterial.red(tile.tint),g=WaterVisualMaterial.green(tile.tint),blue=WaterVisualMaterial.blue(tile.tint);double x=tile.x,z=tile.z,y=tile.top;
  if(tile.foam){if(reference)ReferenceWaveEmitter.foamTop(b,ORIGIN,STILL,x,y,z,r,g,blue,1,tile.light,time,true);else WaveGeometryEmitter.foamTop(b,ORIGIN,STILL,x,y,z,r,g,blue,1,tile.light,time,true);}else if(reference)ReferenceWaveEmitter.quad(b,ORIGIN,STILL,x,y,z,x+1,y,z,x+1,y,z+1,x,y,z+1,r,g,blue,1,tile.light);else WaveGeometryEmitter.quad(b,ORIGIN,STILL,x,y,z,x+1,y,z,x+1,y,z+1,x,y,z+1,r,g,blue,1,tile.light);
  for(int f=0;f<4;f++){float shade=f<2?.8f:.6f;int light=tile.foam?tile.light|512|f<<10:tile.light;var t=tile.foam?STILL:FLOW;if(reference)ReferenceWaveEmitter.vanillaWallRect(b,ORIGIN,t,x,x+1,z,z+1,f,tile.low[f],y,r*shade,g*shade,blue*shade,1,light);else WaveGeometryEmitter.wallRect(b,ORIGIN,t,x,x+1,z,z+1,f,tile.low[f],y,r*shade,g*shade,blue*shade,1,light);}
 }
 static void emit323(VertexConsumer b,Tile tile,double time){float r=WaterVisualMaterial.red(tile.tint),g=WaterVisualMaterial.green(tile.tint),blue=WaterVisualMaterial.blue(tile.tint);double x=tile.x,z=tile.z,y=tile.top;if(tile.foam)WaveGeometryEmitter.foamTop(b,ORIGIN,STILL,x,y,z,r,g,blue,1,tile.light,time,true);else WaveGeometryEmitter.quad(b,ORIGIN,STILL,x,y,z,x+1,y,z,x+1,y,z+1,x,y,z+1,r,g,blue,1,tile.light);for(int f=0;f<4;f++)WaveGeometryEmitter.waterWall(b,ORIGIN,STILL,FLOW,x,z,f,tile.low[f],y,r,g,blue,1,tile.light,tile.foam,time,true);}
 static byte[] bytes(ByteBuffer b){return WaveNativeParityTest.bytes(b);}
 static long allocated(){var t=java.lang.management.ManagementFactory.getThreadMXBean();return t instanceof com.sun.management.ThreadMXBean b?b.getThreadAllocatedBytes(Thread.currentThread().threadId()):-1;}
 static void exportCameras(Path out,String name,MeshData data,Fixture fast,float ex,float ey,float ez)throws Exception{
  var raw=data.vertexBuffer().asFloatBuffer();int count=data.drawState().vertexCount()/4;var points=new org.joml.Vector3f[count];for(int i=0;i<count;i++){int a=i*28,b=a+14;points[i]=new org.joml.Vector3f((raw.get(a)+raw.get(b))/2f,(raw.get(a+1)+raw.get(b+1))/2f,(raw.get(a+2)+raw.get(b+2))/2f);}
  var state=new MeshData.SortState(points,data.drawState().indexType());var sorter=new com.taremon.anchorlib.overlay.client.StableQuadOrder();
  float[][] cameras={{0,-20,23},{0,-44,23},{0,-30.5f,0},{0,-44,0},{55,-28,0},{300,-20,0},{0,-20,0},{80,-20,55}};
  // Both policies are initialized from the same identity ordering before following camera motion.
  sorter.camera(0,-20,23);fast.quadOrder.geometry(data.vertexBuffer(),data.drawState().vertexCount(),0,-20,23);
  try(var before=new ByteBufferBuilder(65536);var after=new ByteBufferBuilder(65536)){
   for(int i=0;i<cameras.length;i++){var eye=cameras[i];sorter.camera(eye[0],eye[1],eye[2]);fast.quadOrder.camera(eye[0],eye[1],eye[2]);try(var a=state.buildSortedIndexBuffer(before,sorter);var b=fast.quadOrder.indices(after,data.drawState().indexType())){assertArrayEquals(bytes(a.byteBuffer()),bytes(b.byteBuffer()));Files.write(out.resolve(name+"-camera"+i+"-indices.bin"),bytes(a.byteBuffer()));}}
  }fast.quadOrder.geometry(data.vertexBuffer(),data.drawState().vertexCount(),ex,ey,ez);
 }
 @Test void compareOriginalAndOptimizedKernelsAtBothRealAnchorSizes()throws Exception{
  Path out=Path.of("build/validation/waves320");Files.createDirectories(out);var rows=new StringBuilder("side,layout,dt,pipeline,frame,field_ns,geometry_ns,sort_ns,allocated_bytes,quads,upload_bytes,regenerated,reused\n");long verified=0;
  for(int side:new int[]{75,93})for(String layout:List.of("ocean","island","fragmented","covered_cavity","coast_foam"))for(double dt:new double[]{1./3,2,0})try(var base=new Fixture(side,layout);var fast=new Fixture(side,layout)){
   for(int frame=0;frame<72;frame++){double time=2500+frame*dt,amp=frame<36?.25:.65,tide=.5;float ex=dt==0?0:frame%3==0?side+12:0,ey=dt==0?-44:frame%4==0?-44:6,ez=dt==0?23:frame%5==0?-side:23;
    long before=allocated();MeshData a=base.frame(time,amp,tide,false,ex,ey,ez);long ab=allocated()-before;before=allocated();MeshData b=fast.frame(time,amp,tide,true,ex,ey,ez);long bb=allocated()-before;
    assertEquals(a==null,b==null);if(a!=null){assertEquals(a.drawState(),b.drawState());assertArrayEquals(bytes(a.vertexBuffer()),bytes(b.vertexBuffer()));assertArrayEquals(bytes(a.indexBuffer()),bytes(b.indexBuffer()));verified+=a.drawState().vertexCount();
     if((frame==24||frame==60)&&dt>0&&!layout.equals("covered_cavity")){
      String name=side+"-"+layout+(dt>1?"-slow":"-normal")+(frame==60?"-storm":"");Files.write(out.resolve(name+"-vertices.bin"),bytes(a.vertexBuffer()));Files.write(out.resolve(name+"-indices.bin"),bytes(a.indexBuffer()));exportCameras(out,name,a,fast,ex,ey,ez);Files.writeString(out.resolve(name+".json"),"{\"side\":"+side+",\"layout\":\""+layout+"\",\"vertices\":"+a.drawState().vertexCount()+",\"indices\":"+a.drawState().indexCount()+",\"index_bytes\":"+a.drawState().indexType().bytes+",\"time\":"+time+"}");
     }
     a.close();b.close();
    }
    if(frame>=12)for(boolean opt:new boolean[]{false,true}){var f=opt?fast:base;rows.append(side+","+layout+","+dt+","+(opt?"optimized":"original")+","+frame+","+f.field+","+f.geometry+","+f.sort+","+(opt?bb:ab)+","+f.quads+","+f.bytes+","+f.regenerated+","+f.reused+"\n");}
   }
  }
  Files.writeString(out.resolve("cpu-raw.csv"),rows);System.out.println("WAVE_FULL_FIXTURE_VERTEX_PARITY="+verified+"; CPU kernels only, not FPS; 75/93, five layouts, 3 rates, 72 frames each.");
 }
}
