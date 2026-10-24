package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import java.nio.ByteOrder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaterSeam018GeometryTest {
 @Test void oneContinuousWallHasNoSplitOrUvResetAtTheOldVanillaSurface(){
  for(int side=0;side<4;side++)try(var arena=new ByteBufferBuilder(8192)){
   var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);
   WaveGeometryEmitter.wallRect(b,new WaveGeometryEmitter.Origin(0,64,0),new WaveSprite(0,1,0,1,true,new Object()),0,1,0,1,side,64,65.25,.2f,.4f,.7f,.6f,0xf000f0);
   try(var mesh=b.build()){var data=mesh.vertexBuffer().order(ByteOrder.nativeOrder());assertEquals(8,mesh.drawState().vertexCount());
    for(int i=0;i<data.remaining();i+=28){float y=data.getFloat(i+4),v=data.getFloat(i+16);assertTrue(y==0||y==1||y==1.25f);float expected=y==0?.5f:y==1&&i<112?0:y==1?.5f:.375f;assertEquals(expected,v,1e-6);assertEquals(side<2?side==0?.001:.999:side==2?.001:.999,data.getFloat(i+(side<2?8:0)),1e-6);}
   }
  }
 }
}
