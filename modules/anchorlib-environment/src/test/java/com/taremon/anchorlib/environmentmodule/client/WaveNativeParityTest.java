package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;import net.minecraft.core.BlockPos;import org.junit.jupiter.api.Test;import org.joml.Vector3f;import java.nio.*;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class WaveNativeParityTest {
 static final WaveSprite STILL=new WaveSprite(.125f,.1875f,.25f,.3125f,false,new Object()),FLOW=new WaveSprite(.375f,.5f,.25f,.375f,true,new Object());
 static final WaveGeometryEmitter.Origin ORIGIN=new WaveGeometryEmitter.Origin(29999950,96,-29999950);
 static byte[] bytes(ByteBuffer data){byte[] b=new byte[data.remaining()];data.duplicate().get(b);return b;}
 static void emit(VertexConsumer out,boolean reference,WaveGeometryEmitter.Origin origin,WaveSprite still,WaveSprite flow,double x,double floor,double top,double z,int tint,int light,boolean foam,double time,boolean shader){
  float r=WaterVisualMaterial.red(tint),g=WaterVisualMaterial.green(tint),b=WaterVisualMaterial.blue(tint),a=WaterVisualMaterial.alpha(tint);
  if(foam){if(reference)ReferenceWaveEmitter.foamTop(out,origin,still,x,top,z,r,g,b,a,light,time,shader);else WaveGeometryEmitter.foamTop(out,origin,still,x,top,z,r,g,b,a,light,time,shader);}else{
   if(reference)ReferenceWaveEmitter.quad(out,origin,still,x,top,z,x+1,top,z,x+1,top,z+1,x,top,z+1,r,g,b,a,light);else WaveGeometryEmitter.quad(out,origin,still,x,top,z,x+1,top,z,x+1,top,z+1,x,top,z+1,r,g,b,a,light);
  }
  for(int face=0;face<4;face++){float[] color=foam&&!shader?ShoreFoam.color(r,g,b,(int)x*16,(int)z*16,time):new float[]{r,g,b};float shade=face<2?.8f:.6f;int packed=foam&&shader?light|512|face<<10:light;
   if(reference)ReferenceWaveEmitter.vanillaWallRect(out,origin,foam?still:flow,x,x+1,z,z+1,face,floor,top,color[0]*shade,color[1]*shade,color[2]*shade,a,packed);else WaveGeometryEmitter.wallRect(out,origin,foam?still:flow,x,x+1,z,z+1,face,floor,top,color[0]*shade,color[1]*shade,color[2]*shade,a,packed);
  }
 }
 @Test void packedVerticesAndNativeSortedIndicesAreIdenticalIncludingFoamAndWalls(){var random=new Random(319);long comparisons=0;for(boolean shader:new boolean[]{false,true})for(boolean foam:new boolean[]{false,true})try(var cache=new WaveGeometryCache();var arena=new ByteBufferBuilder(65536)){
  var order=new WaveQuadOrder();var keys=new ArrayList<BlockPos>();for(int i=0;i<24;i++)keys.add(new BlockPos(29999960+i,64,-29999960));
  for(int frame=0;frame<24;frame++){
   float ex=frame%4==0?0:80+frame,ey=frame%3==0?-64:12,ez=frame%2==0?22:-42;cache.begin();var builder=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);
   for(int i=0;i<keys.size();i++){var key=keys.get(i);double floor=65.002,top=floor+(i%3==0?0:((i+frame/6)%16)/8.);int tint=0xb6194a72+i*3,light=(i%16)*16|((frame%16)*16<<16);double time=frame*.333;
    emit(builder,true,ORIGIN,STILL,FLOW,key.getX(),floor,top,key.getZ(),tint,light,foam,time,shader);
    var slot=cache.plan(key,floor,top,floor,floor,floor,floor,tint,light,15,foam,1,STILL,FLOW,time,shader);
    if(slot.changed)emit(slot,false,ORIGIN,STILL,FLOW,key.getX(),floor,top,key.getZ(),tint,light,foam,time,shader);
   }
   try(var expected=builder.build();var nativeIndices=new ByteBufferBuilder(65536);var actual=cache.assemble(keys,order,ex,ey,ez)){
    var stable=new com.taremon.anchorlib.overlay.client.StableQuadOrder();stable.camera(ex,ey,ez);var state=expected.sortQuads(nativeIndices,stable);assertEquals(expected.drawState(),actual.drawState());assertArrayEquals(bytes(expected.vertexBuffer()),bytes(actual.vertexBuffer()));assertArrayEquals(bytes(expected.indexBuffer()),bytes(actual.indexBuffer()));comparisons+=expected.drawState().vertexCount();
    // Every camera-only index update uses the original StableQuadOrder policy.
    float nx=ex+.003f,ny=ey+.005f,nz=ez+.001f;boolean before=stable.camera(nx,ny,nz),after=order.camera(nx,ny,nz);assertEquals(before,after);try(var indices=order.indices(nativeIndices,actual.drawState().indexType());var reference=state.buildSortedIndexBuffer(nativeIndices,stable)){assertArrayEquals(bytes(reference.byteBuffer()),bytes(indices.byteBuffer()));}
   }
  }
 }System.out.println("WAVE_NATIVE_VERTEX_COMPARISONS="+comparisons);}
 @Test void cacheReusesOnlyUnchangedBlocksAndReleasesRemovedKeys(){try(var cache=new WaveGeometryCache()){
  var order=new WaveQuadOrder();var key=new BlockPos(0,64,0);cache.begin();var slot=cache.plan(key,0,1,0,0,0,0,0xff336699,240,0,false,1,STILL,FLOW,0,true);emit(slot,false,new WaveGeometryEmitter.Origin(0,0,0),STILL,FLOW,0,0,1,0,0xff336699,240,false,0,true);
  try(var data=cache.assemble(List.of(key),order,0,2,0)){assertNotNull(data);}cache.begin();slot=cache.plan(key,0,1,0,0,0,0,0xff336699,240,0,false,1,STILL,FLOW,999,true);assertFalse(slot.changed);try(var data=cache.assemble(List.of(key),order,0,2,0)){assertNotNull(data);}assertEquals(1,cache.reused);
  cache.begin();assertTrue(cache.plan(key,0,1,0,0,0,0,0xff336699,224,0,false,1,STILL,FLOW,999,true).changed);cache.begin();assertNull(cache.assemble(List.of(),order,0,2,0));assertEquals(0,cache.size());
 }}
}
