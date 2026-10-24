package com.taremon.shores.client;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.sun.jna.*;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import org.junit.jupiter.api.*;
import java.nio.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual Minecraft ShaderInstance and production GL upload/draw classes in software EGL. Not an interactive client or laptop FPS test. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class OffscreenBiologySupport {
 interface EGL extends Library {
  Pointer eglGetPlatformDisplay(int platform,Pointer nativeDisplay,long[] attributes);
  int eglInitialize(Pointer display,int[] major,int[] minor);int eglBindAPI(int api);
  int eglChooseConfig(Pointer display,int[] attrs,Pointer[] configs,int size,int[] count);
  Pointer eglCreateContext(Pointer display,Pointer config,Pointer shared,int[] attrs);
  Pointer eglCreatePbufferSurface(Pointer display,Pointer config,int[] attrs);
  int eglMakeCurrent(Pointer display,Pointer draw,Pointer read,Pointer context);
  int eglDestroyContext(Pointer display,Pointer context);int eglDestroySurface(Pointer display,Pointer surface);int eglTerminate(Pointer display);
 }
 /** Mirror packet ingestion when a fixture inserts snapshots without a network connection. */
 static void putCell(BiologyClient.View view, com.taremon.shores.biology.BiologyNetwork.Cell cell) {
  view.cells.put(cell.index(),cell);
  if(BiologyRenderer.renderCandidate(cell))view.renderCandidates.add(cell.index());
  else view.renderCandidates.remove(cell.index());
 }
 EGL egl;Pointer display,context,surface;ZipFile assets;String renderer;org.lwjgl.system.Callback debug;
 @BeforeEach void start()throws Exception{
  net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();egl=Native.load("EGL",EGL.class);display=egl.eglGetPlatformDisplay(0x31DD,null,null);assertNotNull(display);assertEquals(1,egl.eglInitialize(display,new int[1],new int[1]));assertEquals(1,egl.eglBindAPI(0x30A2));var configs=new Pointer[1];var count=new int[1];assertEquals(1,egl.eglChooseConfig(display,new int[]{0x3033,1,0x3040,8,0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3025,24,0x3038},configs,1,count));
  context=egl.eglCreateContext(display,configs[0],null,new int[]{0x3098,3,0x30FB,2,0x30FD,1,0x3038});surface=egl.eglCreatePbufferSurface(display,configs[0],new int[]{0x3057,128,0x3056,128,0x3038});assertNotNull(context);assertEquals(1,egl.eglMakeCurrent(display,surface,surface,context));GL.createCapabilities();if(!RenderSystem.isOnRenderThread())RenderSystem.initRenderThread();
  debug=org.lwjgl.opengl.GLUtil.setupDebugMessageCallback(System.err);renderer=GL11.glGetString(GL11.GL_RENDERER);GL11.glViewport(0,0,128,128);RenderSystem.disableCull();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(.88f,.91f,.95f,1);
  var cache=Path.of(System.getenv().getOrDefault("TAREMON_CACHE_DIR","/tmp/taremon_beta324/build-cache"));assets=new ZipFile(Path.of(System.getProperty("taremon.clientResources",cache.resolve("gradle-user-home/caches/neoformruntime/intermediate_results/stripClient_2d7e78755d8b28f5d42c07f6d2b44b7f333acb44_resourcesOutput.jar").toString())).toFile());
 }
 ShaderInstance shader(String name,VertexFormat format)throws Exception{
  ResourceProvider provider=id->{String file="assets/"+id.getNamespace()+"/"+id.getPath();try{byte[] bytes;if(id.getNamespace().equals("taremon_shores"))bytes=Files.readAllBytes(Path.of("src/main/resources").resolve(file));else bytes=assets.getInputStream(assets.getEntry(file)).readAllBytes();return Optional.of(new Resource((net.minecraft.server.packs.PackResources)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{net.minecraft.server.packs.PackResources.class},(proxy,method,args)->method.getName().equals("packId")?"beta324-offscreen":null),()->new ByteArrayInputStream(bytes)));}catch(Exception e){return Optional.empty();}};
  return new ShaderInstance(provider,ResourceLocation.parse(name),format);
 }
 byte[] pixels(){var raw=MemoryUtil.memAlloc(128*128*4);try{GL11.glReadPixels(0,0,128,128,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,raw);var result=new byte[raw.remaining()];raw.get(result);assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());return result;}finally{MemoryUtil.memFree(raw);}}
 void clear(){RenderSystem.depthMask(true);GL11.glClearColor(.06f,.12f,.20f,.35f);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);}
 long timed(Runnable draw){int q=GL15.glGenQueries();try{GL15.glBeginQuery(GL33.GL_TIME_ELAPSED,q);draw.run();GL15.glEndQuery(GL33.GL_TIME_ELAPSED);return GL33.glGetQueryObjectui64(q,GL15.GL_QUERY_RESULT);}finally{GL15.glDeleteQueries(q);}}
 @AfterEach void stop()throws Exception{if(assets!=null)assets.close();if(debug!=null)debug.free();if(egl!=null&&display!=null){egl.eglMakeCurrent(display,null,null,null);GL.setCapabilities(null);if(surface!=null)egl.eglDestroySurface(display,surface);if(context!=null)egl.eglDestroyContext(display,context);egl.eglTerminate(display);}}

}
