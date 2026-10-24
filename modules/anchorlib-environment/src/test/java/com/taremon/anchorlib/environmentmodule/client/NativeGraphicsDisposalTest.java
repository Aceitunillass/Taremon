package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import org.joml.Matrix4f;
import org.junit.jupiter.api.*;
import org.lwjgl.opengl.*;
import static org.junit.jupiter.api.Assertions.*;
/** Real EGL objects and production upload/draw/close; workers own no GL context. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class NativeGraphicsDisposalTest {
 private final NativeGpuParityTest fixture=new NativeGpuParityTest();
 @BeforeEach void start()throws Exception{fixture.start();}
 @AfterEach void stop()throws Exception{RenderResources.drain();fixture.stop();}
 private record Handles(int vao,int vbo,int ibo,long fence){}
 private static Object field(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
 private static ArrayList<Handles> handles(StreamedWaveMesh mesh)throws Exception{
  var out=new ArrayList<Handles>();for(Object s:(Object[])field(mesh,"stores"))if((int)field(s,"vao")!=0)out.add(new Handles((int)field(s,"vao"),(int)field(s,"vbo"),(int)field(s,"ibo"),(long)field(s,"fence")));return out;
 }
 private void exercise(boolean loseContext)throws Exception{
  try(var shader=fixture.shader("minecraft:position_color",DefaultVertexFormat.PARTICLE);var wave=new WavePipelineBenchmarkTest.Fixture(75,"coast_foam",true);var mesh=new StreamedWaveMesh()){
   try(var data=wave.frame(2500,.25,.5,true,0,-23,40,true)){
    assertNotNull(data);mesh.update(wave.cache.sparseArena(),data.indexBuffer(),data.drawState().indexType(),data.drawState().indexCount(),wave.cache.sparseIndexVersion());
    mesh.drawWithShader(new Matrix4f(),new Matrix4f(),shader,null);
   }
   var old=handles(mesh);assertFalse(old.isEmpty());assertTrue(old.stream().anyMatch(h->h.fence!=0));
   var caps=GL.getCapabilities();if(loseContext)GL.setCapabilities(null);
   try{
    var failure=new java.util.concurrent.atomic.AtomicReference<Throwable>();Thread t=new Thread(()->{try{mesh.close();mesh.close();RenderResources.drain();}catch(Throwable e){failure.set(e);}},"Server thread");
    t.start();t.join();assertNull(failure.get());if(loseContext)RenderResources.drain();
   }finally{if(loseContext)GL.setCapabilities(caps);}
   for(var h:old){assertTrue(GL15.glIsBuffer(h.vbo));assertTrue(GL30.glIsVertexArray(h.vao));if(h.fence!=0)assertTrue(GL32.glIsSync(h.fence));}
   assertTrue(handles(mesh).isEmpty());RenderResources.drain();mesh.close();RenderResources.drain();
   for(var h:old){assertFalse(GL15.glIsBuffer(h.vbo));assertFalse(GL15.glIsBuffer(h.ibo));assertFalse(GL30.glIsVertexArray(h.vao));if(h.fence!=0)assertFalse(GL32.glIsSync(h.fence));}
   assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());
  }
 }
 @Test void serverThreadRetiresPersistentBuffersAndFencesWithoutOpenGlCalls()throws Exception{exercise(false);}
 @Test void noContextMeansNoDeletionUntilRenderContextReturns()throws Exception{exercise(true);}
 @Test void cloudUniformBuffersAndFencesAreAlsoDeferredFromServerThread()throws Exception{
  try(var shader=fixture.shader("anchorlib_environment:local_clouds",DefaultVertexFormat.POSITION_COLOR);var plan=new CloudMeshPlan(319,com.taremon.anchorlib.environment.AnchorGeometry.CUBE_75);var gpu=new CloudGpuMesh()){
   var p=new com.taremon.anchorlib.environmentmodule.sky.LocalSkyProfile(319,0,0,37.5,16,5600,0,0,true,com.taremon.anchorlib.environment.AnchorGeometry.CUBE_75);
   var c=new com.taremon.anchorlib.environmentmodule.sky.LocalClimateView(319,0,0,1,5600,.5,1,.5,-2,0,1);plan.frame(p,c,2500,.7,0,10,15,(x,y,z,X,Y,Z)->true);gpu.draw(plan,new Matrix4f(),new Matrix4f(),shader,null);
   int vbo=(int)field(gpu,"vbo");assertTrue(GL15.glIsBuffer(vbo));var stores=new ArrayList<long[]>();
   for(Object s:(Object[])field(gpu,"stores"))if((int)field(s,"vao")!=0)stores.add(new long[]{(int)field(s,"vao"),(int)field(s,"ibo"),(int)field(s,"parametersBuffer"),(long)field(s,"fence")});
   assertFalse(stores.isEmpty());Thread t=new Thread(gpu::close,"Server thread");t.start();t.join();assertEquals(0,field(gpu,"vbo"));assertTrue(GL15.glIsBuffer(vbo));RenderResources.drain();gpu.close();assertFalse(GL15.glIsBuffer(vbo));
   for(var s:stores){assertFalse(GL30.glIsVertexArray((int)s[0]));assertFalse(GL15.glIsBuffer((int)s[1]));assertFalse(GL15.glIsBuffer((int)s[2]));if(s[3]!=0)assertFalse(GL32.glIsSync(s[3]));}
   assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());
  }
 }
 @Test void shutdownDeletesBeforeContextReleaseAndIgnoresLateRequests()throws Exception{
  Thread render=Thread.currentThread();var q=new RenderDisposalQueue(()->Thread.currentThread()==render);int b=GL15.glGenBuffers();GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,b);GL15.glBufferData(GL15.GL_ARRAY_BUFFER,64,GL15.GL_STATIC_DRAW);
  Thread t=new Thread(()->q.submit(()->GL15.glDeleteBuffers(b)));t.start();t.join();assertTrue(GL15.glIsBuffer(b));q.shutdown();assertFalse(GL15.glIsBuffer(b));
  var caps=GL.getCapabilities();GL.setCapabilities(null);try{q.submit(()->fail("Native call after context teardown"));q.drain();}finally{GL.setCapabilities(caps);}assertEquals(0,q.pendingCount());
 }
 @Test void pendingUnloadCannotReenterDirectSurfaceReset()throws Exception{
  var f=WaveRenderer.class.getDeclaredField("surfaces");f.setAccessible(true);var surfaces=(Map<Long,Object>)f.get(null);assertTrue(surfaces.isEmpty());
  var type=Class.forName(WaveRenderer.class.getName()+"$Surface");var constructor=type.getDeclaredConstructor(com.taremon.anchorlib.environmentmodule.sky.LocalSkyProfile.class);constructor.setAccessible(true);
  var mf=type.getDeclaredField("mesh");mf.setAccessible(true);var meshes=new ArrayList<VertexBuffer>();
  try{
   for(long id=1;id<=2;id++){
    var p=new com.taremon.anchorlib.environmentmodule.sky.LocalSkyProfile(id,0,0,31,16,5600,0,0);var surface=constructor.newInstance(p);var mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);meshes.add(mesh);mf.set(surface,mesh);surfaces.put(id,surface);
   }
   Thread t=new Thread(WaveRenderer::clear,"Server thread");t.start();t.join();assertEquals(2,surfaces.size());assertDoesNotThrow(WaveRenderer::clear);RenderResources.drain();assertTrue(surfaces.isEmpty());for(var m:meshes)assertTrue(m.isInvalid());assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());
  }finally{WaveRenderer.clear();RenderResources.drain();}
 }
 @Test void retiringGpuObjectsCannotExecutePendingLogicalResetsInsideAnActiveIterator()throws Exception{
  var order=new ArrayList<String>();Thread t=new Thread(()->RenderResources.reset(()->order.add("reset")));t.start();t.join();RenderResources.release(()->order.add("gpu"));assertEquals(List.of("gpu"),order);RenderResources.drain();assertEquals(List.of("gpu","reset"),order);
 }

 @Test void resourceReloadRetiresGpuBuffersButKeepsIncrementalTidalTopology()throws Exception{
  var f=OceanClient.class.getDeclaredField("fields");f.setAccessible(true);var fields=(Map<Long,Object>)f.get(null);
  var geometry=com.taremon.anchorlib.environment.AnchorGeometry.CUBE_75;
  var frame=new com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork.Frame("minecraft:overworld",net.minecraft.core.BlockPos.ZERO,7,geometry,0,1,5,new int[geometry.cellCount()],List.of());
  var type=Arrays.stream(OceanClient.class.getDeclaredClasses()).filter(c->c.getSimpleName().equals("Field")).findFirst().orElseThrow();
  var constructor=type.getDeclaredConstructor(frame.getClass());constructor.setAccessible(true);var value=constructor.newInstance(frame);
  var ff=type.getDeclaredField("frame");ff.setAccessible(true);ff.set(value,frame);
  var tidal=type.getDeclaredField("tidal");tidal.setAccessible(true);((int[])tidal.get(value))[10]=123;
  var mf=OceanClient.class.getDeclaredField("mesh");mf.setAccessible(true);var buffer=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
  try{
   fields.put(0L,value);mf.set(null,buffer);OceanClient.resourcesReloaded();RenderResources.drain();
   assertSame(value,fields.get(0L));assertEquals(123,((int[])tidal.get(value))[10]);assertTrue(buffer.isInvalid());assertNull(mf.get(null));
  }finally{OceanClient.clear();RenderResources.drain();buffer.close();}
 }

 @Test void failedFencePollCannotBeSilentlyTreatedAsABusyStore(){
  assertTrue(GpuFence.ready(0,"test"));long fence=GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE,0);
  assertTrue(GL32.glIsSync(fence));GL32.glDeleteSync(fence);
  var failure=assertThrows(IllegalStateException.class,()->GpuFence.ready(fence,"test"));
  assertTrue(failure.getMessage().contains("GL_WAIT_FAILED"));assertTrue(failure.getMessage().contains("test"));
  assertEquals(GL11.GL_INVALID_VALUE,GL11.glGetError());assertEquals(GL11.GL_NO_ERROR,GL11.glGetError());
 }
}
