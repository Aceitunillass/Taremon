package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import org.junit.jupiter.api.*;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import java.nio.*;
import static org.junit.jupiter.api.Assertions.*;
/** Render the actual terrain-water and wave shaders with a nonuniform, interpolated lightmap. No game client. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class WaterSeam018GraphicsTest {
 final NativeGpuParityTest gl=new NativeGpuParityTest();
 @BeforeEach void start()throws Exception{gl.start();}
 @AfterEach void stop()throws Exception{gl.stop();}
 int texture(int side,boolean light){int id=GL11.glGenTextures();RenderSystem.activeTexture(GL13.GL_TEXTURE0);com.mojang.blaze3d.platform.GlStateManager._bindTexture(0);com.mojang.blaze3d.platform.GlStateManager._bindTexture(id);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_S,GL12.GL_CLAMP_TO_EDGE);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_T,GL12.GL_CLAMP_TO_EDGE);var b=MemoryUtil.memAlloc(side*side*4);try{for(int y=0;y<side;y++)for(int x=0;x<side;x++)b.put((byte)(light?20+x*12:180+x*3)).put((byte)(light?15+y*14:195+y*2)).put((byte)(light?50+(x+y)*5:220)).put((byte)(light?255:160));b.flip();GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,side,side,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);}finally{MemoryUtil.memFree(b);}return id;}
 @Test void continuousWaterMatchesTerrainMaterialAtEveryLightLevel()throws Exception{
  int water=texture(16,false),light=texture(16,true);RenderSystem.setShaderTexture(0,water);RenderSystem.setShaderTexture(2,light);RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShaderFogStart(1);RenderSystem.setShaderFogEnd(6);RenderSystem.setShaderFogColor(.03f,.08f,.13f,1);RenderSystem.setShaderFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
  var projection=new Matrix4f().ortho(-.65f,.65f,-.65f,.65f,.1f,10);var view=new Matrix4f();
  try(var vanilla=gl.shader("minecraft:rendertype_translucent",DefaultVertexFormat.BLOCK);var waves=gl.shader("anchorlib_environment:local_waves",DefaultVertexFormat.PARTICLE);var arena=new ByteBufferBuilder(8192);var indices=new ByteBufferBuilder(8192);var vbo=new VertexBuffer(VertexBuffer.Usage.DYNAMIC)){
   waves.getUniform("CameraRelative").set(0f,0f,0f);waves.getUniform("AnchorFraction").set(0f,0f,0f);waves.getUniform("AnchorBlock").set(0,0,0);waves.getUniform("FoamTime").set(0f);
   for(int sky=0;sky<16;sky++)for(int block:new int[]{0,3,8,15}){int packed=sky*16<<16|block*16;
    var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.BLOCK);
    for(float[] p:new float[][]{{-.5f,-.5f,0,.5f},{.5f,-.5f,.5f,.5f},{.5f,.5f,.5f,0},{-.5f,.5f,0,0}})b.addVertex(p[0],p[1],-2).setColor(.12f,.30f,.48f,.7f).setUv(p[2],p[3]).setLight(packed).setNormal(0,0,-1);
    try(var mesh=b.build()){mesh.sortQuads(indices,VertexSorting.DISTANCE_TO_ORIGIN);vbo.bind();vbo.upload(mesh);}gl.clear();vanilla.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);vanilla.apply();vbo.draw();vanilla.clear();VertexBuffer.unbind();var expected=gl.pixels();assertFalse(java.util.Arrays.equals(java.util.Arrays.copyOfRange(expected,0,4),java.util.Arrays.copyOfRange(expected,(64*128+64)*4,(64*128+64)*4+4)),"The real terrain shader must draw visible water; center="+java.util.Arrays.toString(java.util.Arrays.copyOfRange(expected,(64*128+64)*4,(64*128+64)*4+4)));
    b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);
    WaveGeometryEmitter.wallRect(b,new WaveGeometryEmitter.Origin(.5,.5,2.001),new WaveSprite(0,1,0,1,true,new Object()),0,1,0,1,0,0,1,.12f,.30f,.48f,.7f,packed);
    try(var mesh=b.build()){mesh.sortQuads(indices,VertexSorting.DISTANCE_TO_ORIGIN);vbo.bind();vbo.upload(mesh);}gl.clear();waves.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);waves.apply();vbo.draw();waves.clear();VertexBuffer.unbind();var actual=gl.pixels();int maximum=0;for(int i=0;i<actual.length;i++)maximum=Math.max(maximum,Math.abs((actual[i]&255)-(expected[i]&255)));assertTrue(maximum<=1,"water material discontinuity at sky="+sky+", block="+block+", max channel difference="+maximum);
   }
  }finally{GL11.glDeleteTextures(water);GL11.glDeleteTextures(light);}
 }
}
