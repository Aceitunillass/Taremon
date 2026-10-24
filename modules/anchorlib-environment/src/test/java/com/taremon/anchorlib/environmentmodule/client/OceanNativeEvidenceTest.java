package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;import com.mojang.blaze3d.systems.RenderSystem;
import com.taremon.anchorlib.environment.*;import com.taremon.anchorlib.environmentmodule.ocean.*;
import org.junit.jupiter.api.*;import static org.junit.jupiter.api.Assertions.*;
import org.lwjgl.opengl.*;import org.lwjgl.system.MemoryUtil;import org.joml.Matrix4f;
import java.nio.file.*;import java.awt.image.BufferedImage;import javax.imageio.ImageIO;
/** Actual production streak vertices + Minecraft position_color ShaderInstance on OpenGL. Not an in-game screenshot. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class OceanNativeEvidenceTest {
 NativeGpuParityTest gpu=new NativeGpuParityTest();int fb,color,depth;
 @BeforeEach void start()throws Exception{gpu.start();fb=GL30.glGenFramebuffers();GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,fb);color=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,color);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,512,512,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,(java.nio.ByteBuffer)null);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,color,0);depth=GL30.glGenRenderbuffers();GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER,depth);GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER,GL30.GL_DEPTH_COMPONENT24,512,512);GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER,GL30.GL_DEPTH_ATTACHMENT,GL30.GL_RENDERBUFFER,depth);assertEquals(GL30.GL_FRAMEBUFFER_COMPLETE,GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER));GL11.glViewport(0,0,512,512);}
 @AfterEach void end()throws Exception{GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,0);GL30.glDeleteFramebuffers(fb);GL30.glDeleteRenderbuffers(depth);GL11.glDeleteTextures(color);gpu.stop();}
 @Test void visibleTracersUseConservativeSimulatorVectorsAndRealShader()throws Exception{
  var out=Path.of("build/validation/beta325/visual-frames");Files.createDirectories(out);var f=new OceanConservationTest.Fixture(1);var geometry=AnchorGeometry.CUBE_75;
  for(int cursor=0;cursor<f.count();cursor++){int i=f.index(cursor);f.setSalinity(i,CellKey3D.x(geometry.keyAtIndex(i))<0?.85:.15);}var solver=new FiniteVolumeOcean(geometry);solver.step(f,80,true);
  double[][] pos=new double[48][3];for(int i=0;i<48;i++){pos[i][0]=-3.7+(i%6)*1.3;pos[i][1]=-3.5+(i/6%4)*2;pos[i][2]=-2.8+(i/24)*4;}
  var view=new Matrix4f().lookAt(9,6,12,0,0,0,0,1,0);var projection=new Matrix4f().perspective((float)Math.toRadians(55),1,.1f,100);var q=new float[12];long checksum=0;var csv=new StringBuilder("frame,draw_ns,quads,vertex_bytes,salt_mass,divergence\n");
  try(var shader=gpu.shader("minecraft:position_color",DefaultVertexFormat.POSITION_COLOR);var mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);var arena=new ByteBufferBuilder(8192)){
   for(int frame=0;frame<320;frame++){if(frame>0&&frame%160==0)solver.step(f,80,true);var builder=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);int quads=0;
    for(var p:pos){int x=Math.max(-1,Math.min(1,(int)Math.floor((p[0]+1)/3))),y=Math.max(-1,Math.min(1,(int)Math.floor((p[1]+1)/3))),z=Math.max(-1,Math.min(1,(int)Math.floor((p[2]+1)/3))),index=f.id(x,y,z);double vx=f.velocity(index,0),vy=f.velocity(index,1),vz=f.velocity(index,2);p[0]+=.5*vx;p[1]+=.5*vy;p[2]+=.5*vz;
     if(Math.abs(p[0])>4||Math.abs(p[1])>4||Math.abs(p[2])>4){p[0]=Math.max(-3.9,Math.min(3.9,p[0]));p[1]=Math.max(-3.9,Math.min(3.9,p[1]));p[2]=Math.max(-3.9,Math.min(3.9,p[2]));}
     if(!CurrentStreak.quad(q,p[0],p[1],p[2],vx,vy,vz,9,6,12))continue;for(int a=0;a<12;a+=3)builder.addVertex(q[a],q[a+1],q[a+2]).setColor(205,231,239,160);quads++;
    }assertTrue(quads>0);long bytes;try(var data=builder.buildOrThrow()){bytes=data.vertexBuffer().remaining();mesh.bind();mesh.upload(data);}gpu.clear();RenderSystem.setShaderColor(1,1,1,1);RenderSystem.depthMask(false);long start=System.nanoTime();mesh.bind();shader.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);shader.apply();mesh.draw();shader.clear();VertexBuffer.unbind();long elapsed=System.nanoTime()-start;
    var raw=MemoryUtil.memAlloc(512*512*4);try{GL11.glReadPixels(0,0,512,512,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,raw);assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());var image=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB);int nonBackground=0;for(int y=0;y<512;y++)for(int x=0;x<512;x++){int at=(y*512+x)*4,r=raw.get(at)&255,g=raw.get(at+1)&255,b=raw.get(at+2)&255;if(r>40&&g>50&&b>70)nonBackground++;image.setRGB(x,511-y,0xff000000|(r<<16)|(g<<8)|b);}assertTrue(nonBackground>20,"real streak pixels "+frame);checksum+=image.getRGB(256,256)+nonBackground;ImageIO.write(image,"png",out.resolve(String.format("frame-%03d.png",frame)).toFile());}finally{MemoryUtil.memFree(raw);}csv.append(frame+","+elapsed+","+quads+","+bytes+","+f.salt()+","+solver.divergenceAfter+"\n");
   }
  }Files.writeString(out.getParent().resolve("streak-native.csv"),csv);Files.writeString(out.getParent().resolve("visual-evidence.txt"),"Renderer: "+gpu.renderer+"\n320 frames, 0.5 world tick/frame (8 seconds at 1x). Production CurrentStreak + Minecraft position_color ShaderInstance. 48 advected tracers, actual FiniteVolumeOcean vectors. Offscreen fixture, not a Minecraft playtest or GTX measurement. checksum="+checksum+"\n");
 }
}
