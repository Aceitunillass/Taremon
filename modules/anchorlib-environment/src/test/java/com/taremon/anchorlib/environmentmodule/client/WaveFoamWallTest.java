package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.nio.*;import java.nio.file.*;
class WaveFoamWallTest {
 @Test void clippingTheLowerSideDoesNotMoveFoamAwayFromItsSurface(){
  var still=new WaveSprite(0,.5f,0,1,false,new Object());var flow=new WaveSprite(.5f,1,0,1,true,new Object());
  try(var bytes=new ByteBufferBuilder(4096)){var b=new BufferBuilder(bytes,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);WaveGeometryEmitter.waterWallRange(b,new WaveGeometryEmitter.Origin(0,0,0),still,flow,0,0,0,64.75,65.0625,65.125,.2f,.4f,.7f,.6f,0xf000f0,true,0,true);try(var mesh=b.build()){var v=mesh.vertexBuffer().order(ByteOrder.nativeOrder());int foam=0,water=0;for(int at=0;at<v.remaining();at+=28){float y=v.getFloat(at+4);if((v.getShort(at+24)&512)!=0){foam++;assertTrue(y>=65&&y<=65.0625);}else{water++;assertTrue(y<=65);}}assertEquals(4,foam);assertTrue(water>0);}}
 }
 @Test void actualParticleVerticesRestrictFoamToTopTwoPixelsAndKeepWaterBelow()throws Exception{
  var still=new WaveSprite(0,.5f,0,1,false,new Object());var flow=new WaveSprite(.5f,1,0,1,true,new Object());
  for(int face=0;face<4;face++)try(var bytes=new ByteBufferBuilder(4096)){
   var b=new BufferBuilder(bytes,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);
   WaveGeometryEmitter.waterWall(b,new WaveGeometryEmitter.Origin(0,0,0),still,flow,0,0,face,0,1.125f,.2f,.4f,.7f,.6f,0xf000f0,true,0,true);
   try(var mesh=b.build()){var v=mesh.vertexBuffer().order(ByteOrder.nativeOrder());float min=Float.POSITIVE_INFINITY,max=Float.NEGATIVE_INFINITY;int foam=0,water=0;
    for(int at=0;at<v.remaining();at+=28){boolean white=(v.getShort(at+24)&512)!=0;float y=v.getFloat(at+4);assertEquals(153,v.get(at+23)&255);if(white){foam++;min=Math.min(min,y);max=Math.max(max,y);}else{water++;assertTrue(y<=1.00001);assertEquals((int)(.2f*(face<2?.8f:.6f)*255),v.get(at+20)&255);}}
    assertTrue(water>0);assertEquals(4,foam);assertEquals(.125f,max-min,1e-6);assertEquals(1,min,1e-6);
    if(face==0){var out=Path.of("build/validation/waves323");Files.createDirectories(out);byte[] data=new byte[v.remaining()];v.get(0,data);Files.write(out.resolve("foam-wall.bin"),data);}
   }
  }
 }
}
