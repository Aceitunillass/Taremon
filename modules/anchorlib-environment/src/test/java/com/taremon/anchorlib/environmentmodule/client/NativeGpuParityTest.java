package com.taremon.anchorlib.environmentmodule.client;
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
class NativeGpuParityTest {
 interface EGL extends Library {
  Pointer eglGetPlatformDisplay(int platform,Pointer nativeDisplay,long[] attributes);
  int eglInitialize(Pointer display,int[] major,int[] minor);int eglBindAPI(int api);
  int eglChooseConfig(Pointer display,int[] attrs,Pointer[] configs,int size,int[] count);
  Pointer eglCreateContext(Pointer display,Pointer config,Pointer shared,int[] attrs);
  Pointer eglCreatePbufferSurface(Pointer display,Pointer config,int[] attrs);
  int eglMakeCurrent(Pointer display,Pointer draw,Pointer read,Pointer context);
  int eglDestroyContext(Pointer display,Pointer context);int eglDestroySurface(Pointer display,Pointer surface);int eglTerminate(Pointer display);
 }
 EGL egl;Pointer display,context,surface;ZipFile assets;String renderer;org.lwjgl.system.Callback debug;
 @BeforeEach void start()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();egl=Native.load("EGL",EGL.class);display=egl.eglGetPlatformDisplay(0x31DD,null,null);assertNotNull(display);assertEquals(1,egl.eglInitialize(display,new int[1],new int[1]));assertEquals(1,egl.eglBindAPI(0x30A2));var configs=new Pointer[1];var count=new int[1];assertEquals(1,egl.eglChooseConfig(display,new int[]{0x3033,1,0x3040,8,0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3025,24,0x3038},configs,1,count));
  context=egl.eglCreateContext(display,configs[0],null,new int[]{0x3098,3,0x30FB,2,0x30FD,1,0x3038});surface=egl.eglCreatePbufferSurface(display,configs[0],new int[]{0x3057,128,0x3056,128,0x3038});assertNotNull(context);assertEquals(1,egl.eglMakeCurrent(display,surface,surface,context));GL.createCapabilities();if(!RenderSystem.isOnRenderThread())RenderSystem.initRenderThread();
  debug=org.lwjgl.opengl.GLUtil.setupDebugMessageCallback(System.err);renderer=GL11.glGetString(GL11.GL_RENDERER);GL11.glViewport(0,0,128,128);RenderSystem.disableCull();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(.88f,.91f,.95f,1);
  var cache=Path.of(System.getenv().getOrDefault("TAREMON_CACHE_DIR","/tmp/taremon_beta324/build-cache"));assets=new ZipFile(Path.of(System.getProperty("taremon.clientResources",cache.resolve("gradle-user-home/caches/neoformruntime/intermediate_results/stripClient_2d7e78755d8b28f5d42c07f6d2b44b7f333acb44_resourcesOutput.jar").toString())).toFile());
 }
 ShaderInstance shader(String name,VertexFormat format)throws Exception{
  ResourceProvider provider=id->{String file="assets/"+id.getNamespace()+"/"+id.getPath();try{byte[] bytes;if(id.getNamespace().equals("anchorlib_environment"))bytes=Files.readAllBytes(Path.of("src/main/resources").resolve(file));else bytes=assets.getInputStream(assets.getEntry(file)).readAllBytes();return Optional.of(new Resource((net.minecraft.server.packs.PackResources)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{net.minecraft.server.packs.PackResources.class},(proxy,method,args)->method.getName().equals("packId")?"beta324-offscreen":null),()->new ByteArrayInputStream(bytes)));}catch(Exception e){return Optional.empty();}};
  return new ShaderInstance(provider,ResourceLocation.parse(name),format);
 }
 byte[] pixels(){var raw=MemoryUtil.memAlloc(128*128*4);try{GL11.glReadPixels(0,0,128,128,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,raw);var result=new byte[raw.remaining()];raw.get(result);assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());return result;}finally{MemoryUtil.memFree(raw);}}
 void clear(){RenderSystem.depthMask(true);GL11.glClearColor(.06f,.12f,.20f,.35f);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);}
 long timed(Runnable draw){int q=GL15.glGenQueries();try{GL15.glBeginQuery(GL33.GL_TIME_ELAPSED,q);draw.run();GL15.glEndQuery(GL33.GL_TIME_ELAPSED);return GL33.glGetQueryObjectui64(q,GL15.GL_QUERY_RESULT);}finally{GL15.glDeleteQueries(q);}}
 @AfterEach void stop()throws Exception{if(assets!=null)assets.close();if(debug!=null)debug.free();if(egl!=null&&display!=null){egl.eglMakeCurrent(display,null,null,null);GL.setCapabilities(null);if(surface!=null)egl.eglDestroySurface(display,surface);if(context!=null)egl.eglDestroyContext(display,context);egl.eglTerminate(display);}}
 @Test void actualCloudShaderAndGlSubmissionMatchWholeAnimatedSequence()throws Exception{
  var out=Path.of("build/validation/beta324");Files.createDirectories(out);var csv=new StringBuilder("frame,reference_submit_ns,new_submit_ns,reference_gpu_ns,new_gpu_ns,vertex_uploads,parameter_bytes,index_bytes,busy_fallbacks\n");
  try(var baseline=shader("minecraft:position_color",DefaultVertexFormat.POSITION_COLOR);var optimized=shader("anchorlib_environment:local_clouds",DefaultVertexFormat.POSITION_COLOR);var plan=new CloudMeshPlan(319,AnchorGeometry.CUBE_75);var gpu=new CloudGpuMesh();var mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);var arena=new ByteBufferBuilder(65536);var ib=new ByteBufferBuilder(65536)){
   var p=new LocalSkyProfile(319,0,0,37.5,16,5600,0,0,true,AnchorGeometry.CUBE_75);var c=new LocalClimateView(319,0,0,1,5600,.5,1,.5,-2,0,1);
   for(int f=0;f<120;f++){double time=f<60?2500+f/3.:5600*(f-60)/59.,coverage=.5+.45*Math.sin(f*.075);var eye=new Vec3(Math.sin(f*.13)*18,10,Math.cos(f*.07)*15);var view=new Matrix4f().lookAt((float)eye.x,(float)eye.y,(float)eye.z,(float)eye.x,(float)eye.y+1,(float)eye.z,0,0,-1);var projection=new Matrix4f().ortho(-30,30,-30,30,.1f,100);
    long start=System.nanoTime();try(var data=CloudAnimationParityTest.reference(plan,p,c,time,coverage,eye,arena,ib)){mesh.bind();mesh.upload(data);}long old=System.nanoTime()-start;clear();RenderSystem.depthMask(false);long[] drawSubmit={0};long oldGpu=timed(()->{long begin=System.nanoTime();mesh.bind();baseline.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);baseline.apply();mesh.draw();baseline.clear();VertexBuffer.unbind();drawSubmit[0]=System.nanoTime()-begin;});old+=drawSubmit[0];var before=pixels();
    start=System.nanoTime();var frustum=new net.minecraft.client.renderer.culling.Frustum(new Matrix4f(view).setTranslation(0,0,0),projection);frustum.prepare(eye.x,eye.y,eye.z);plan.frame(p,c,time,coverage,eye.x,eye.y,eye.z,(x,y,z,X,Y,Z)->frustum.isVisible(new net.minecraft.world.phys.AABB(x-1e-4,y-1e-4,z-1e-4,X+1e-4,Y+1e-4,Z+1e-4)));long newCpu=System.nanoTime()-start;clear();RenderSystem.depthMask(false);long lastParams=gpu.parameterBytes,lastIndices=gpu.indexBytes;long gpuNs=timed(()->{long begin=System.nanoTime();gpu.draw(plan,view,projection,optimized,null);drawSubmit[0]=System.nanoTime()-begin;});long submission=drawSubmit[0];var after=pixels();assertArrayEquals(before,after,"animated cloud frame "+f);assertEquals(1,gpu.vertexUploads);csv.append(f+","+old+","+(newCpu+submission)+","+oldGpu+","+gpuNs+","+gpu.vertexUploads+","+(gpu.parameterBytes-lastParams)+","+(gpu.indexBytes-lastIndices)+","+gpu.busyFallbacks+"\n");
   }
  }Files.writeString(out.resolve("cloud-egl-raw.csv"),csv);Files.writeString(out.resolve("egl-renderer.txt"),renderer+"\nReal Minecraft ShaderInstance + production CloudGpuMesh; software EGL, no laptop FPS measurement.\n");
 }
 @Test void actualPersistentWaveWritesNeverProduceStaleBuffers()throws Exception{
  var out=Path.of("build/validation/beta324");Files.createDirectories(out);var csv=new StringBuilder("frame,reference_vertex_bytes,new_vertex_bytes,new_index_bytes,partial_writes,full_initializations,busy_fallbacks\n");
  try(var shader=shader("minecraft:position_color",DefaultVertexFormat.PARTICLE);var a=new WavePipelineBenchmarkTest.Fixture(75,"coast_foam",true);var b=new WavePipelineBenchmarkTest.Fixture(75,"coast_foam",true);var mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);var gpu=new StreamedWaveMesh()){
   var view=new Matrix4f().lookAt(0,-23,40,0,-31,0,0,1,0);var projection=new Matrix4f().perspective((float)Math.toRadians(70),1,.1f,200);
   for(int f=0;f<90;f++){double time=2500+f/3.,amp=f<45?.25:.65;var beforeData=a.frame(time,amp,.5,true,0,-23,40);var afterData=b.frame(time,amp,.5,true,0,-23,40,true);
    try(beforeData;afterData){if(beforeData==null)continue;SparseWaveParityTest.equal(beforeData,afterData);long oldBytes=beforeData.vertexBuffer().remaining();mesh.bind();mesh.upload(beforeData);assertEquals(0,GL11.glGetError(),"reference upload");gpu.update(b.cache.sparseArena(),afterData.indexBuffer(),afterData.drawState().indexType(),afterData.drawState().indexCount(),b.cache.sparseIndexVersion());assertEquals(0,GL11.glGetError(),"sparse upload frame "+f);clear();RenderSystem.depthMask(true);mesh.bind();shader.setDefaultUniforms(VertexFormat.Mode.QUADS,view,projection,null);shader.apply();mesh.draw();shader.clear();VertexBuffer.unbind();assertEquals(0,GL11.glGetError(),"reference draw frame "+f);var expected=pixels();clear();gpu.drawWithShader(view,projection,shader,null);assertEquals(0,GL11.glGetError(),"sparse draw frame "+f);assertArrayEquals(expected,pixels(),"mapped wave frame "+f);csv.append(f+","+oldBytes+","+gpu.vertexBytes+","+gpu.indexBytes+","+gpu.partialCalls+","+gpu.fullUploads+","+gpu.busyFallbacks+"\n");}
   }
  }Files.writeString(out.resolve("wave-egl-raw.csv"),csv);
 }
}
