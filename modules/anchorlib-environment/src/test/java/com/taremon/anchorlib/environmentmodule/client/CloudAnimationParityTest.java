package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.*;
import java.nio.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class CloudAnimationParityTest {
 @BeforeAll static void bootstrap(){WeatherBufferLifecycleTest.bootstrap();}
 // Beta 3.23's emitter, including its double arithmetic, per-column clipping, byte colours and native stable sorter.
 static MeshData reference(CloudMeshPlan plan,LocalSkyProfile p,LocalClimateView c,double time,double coverage,Vec3 eye,ByteBufferBuilder arena,ByteBufferBuilder indices){
  var pose=new PoseStack();var b=new BufferBuilder(arena,VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);int i=0;
  for(var cloud:plan.clouds){double density=SolarClimate.smooth((coverage*plan.clouds.size()-i++)/4),gather=CloudMotion.canopy(coverage)*.25;var motion=CloudMotion.position(cloud.mode(),cloud.x(),cloud.z(),cloud.drift(),cloud.offset(),time,p.geometry().sideBlocks()/2.);double x=motion.x()*(1-gather),z=motion.z()*(1-gather),y=c.anchorY()+p.geometry().sideBlocks()/2.-6+cloud.offset()*3;
   float alpha=(float)((.18+.55*coverage)*density*motion.fade()*SolarClimate.smooth((p.geometry().sideBlocks()/2.-(p.geometry().shape()==AnchorShape.CUBE?Math.max(Math.abs(x+cloud.width()*.5),Math.abs(z+cloud.depth()*.5)):Math.hypot(x+cloud.width()*.5,z+cloud.depth()*.5)))/5));if(alpha<=.001)continue;
   for(int dx=0;dx<cloud.width();dx++)for(int dz=0;dz<cloud.depth();dz++){if(dx==cloud.width()-1&&dz==cloud.depth()-1)continue;double X=x+dx,Z=z+dz,h=CloudGeometry.height(dx,dz,cloud.width(),cloud.depth(),i);
    if(c.contains(p,p.centerX()+X,y,p.centerZ()+Z)&&c.contains(p,p.centerX()+X+1,y+h,p.centerZ()+Z+1))LocalWeatherRenderer.cloudColumn(pose,b,X,y-c.anchorY(),Z,h,CloudGeometry.height(dx-1,dz,cloud.width(),cloud.depth(),i),CloudGeometry.height(dx+1,dz,cloud.width(),cloud.depth(),i),CloudGeometry.height(dx,dz-1,cloud.width(),cloud.depth(),i),CloudGeometry.height(dx,dz+1,cloud.width(),cloud.depth(),i),alpha);
   }
  }
  double cover=CloudMotion.canopy(coverage);if(cover>.001)for(var row:CloudCanopy.strips(p.geometry())){double Y=p.geometry().sideBlocks()/2.-2.5;LocalWeatherRenderer.quad(pose,b,row.x(),Y,row.z(),row.maxX(),Y,row.z(),row.maxX(),Y,row.maxZ(),row.x(),Y,row.maxZ(),.70f,.73f,.78f,(float)(.97*cover));}
  var data=b.build();if(data!=null)data.sortQuads(indices,VertexSorting.byDistance((float)(eye.x-p.centerX()),(float)(eye.y-c.anchorY()),(float)(eye.z-p.centerZ())));return data;
 }
 static int index(ByteBuffer b,int at,VertexFormat.IndexType type){return type==VertexFormat.IndexType.SHORT?b.getShort(at*2)&65535:b.getInt(at*4);}
 static byte[] decoded(CloudMeshPlan plan){var b=ByteBuffer.allocate(plan.totalQuads*64).order(ByteOrder.nativeOrder());for(int v=0;v<plan.totalQuads*4;v++){int src=v*16;for(int axis=0;axis<3;axis++)b.putFloat(plan.coordinate(src,axis));for(int k=0;k<3;k++)b.put(plan.vertices.get(src+12+k));b.put((byte)Math.round(plan.parameters[plan.cloud(src)*16+13]*255));}return b.array();}
 static void equal(MeshData expected,CloudMeshPlan plan){if(expected==null){assertEquals(0,plan.count);return;}assertEquals(expected.drawState().indexCount(),plan.count*6);
  var a=expected.vertexBuffer().order(ByteOrder.nativeOrder());var ai=expected.indexBuffer().order(ByteOrder.nativeOrder());var bi=plan.indexBytes().order(ByteOrder.nativeOrder());
  for(int n=0;n<plan.count*6;n++){int av=index(ai,n,expected.drawState().indexType())*16,bv=index(bi,n,plan.indexType)*16;
   for(int axis=0;axis<3;axis++)assertEquals(Float.floatToIntBits(a.getFloat(av+axis*4)),Float.floatToIntBits(plan.coordinate(bv,axis)),"coordinate "+n+":"+axis);
   for(int k=0;k<3;k++)assertEquals(a.get(av+12+k),plan.vertices.get(bv+12+k));assertEquals(a.get(av+15)&255,Math.round(plan.parameters[plan.cloud(bv)*16+13]*255));
  }
 }
 @Test void animatedCoordinatesByteColoursClippingAndOrderMatchAcrossWholeCycles()throws Exception{
  var out=Path.of("build/validation/beta324");Files.createDirectories(out);var csv=new StringBuilder("side,seed,frame,time,coverage,baseline_cpu_ns,new_cpu_ns,baseline_allocated,new_allocated,quads,baseline_vertex_bytes,new_vertex_bytes,parameter_bytes,new_index_bytes\n");long verified=0;
  for(var geometry:new AnchorGeometry[]{AnchorGeometry.CUBE_75,AnchorGeometry.CUBE_93,AnchorGeometry.LEGACY})for(long seed:new long[]{0,319,997})try(var plan=new CloudMeshPlan(seed,geometry);var arena=new ByteBufferBuilder(65536);var ib=new ByteBufferBuilder(65536)){
   var p=new LocalSkyProfile(seed,-120.5,83.5,geometry.sideBlocks()/2.,16,5600,0,0,true,geometry);var c=new LocalClimateView(seed,-40,0,1,5600,.5,1,.5,-2,0,1);
   for(int frame=0;frame<240;frame++){double time=frame<120?2500+frame/3.:((frame-120)/119.)*5600,coverage=frame<80?.25:frame<120?.9:(.5+.5*Math.sin(frame*.09));var eye=new Vec3(p.centerX()+Math.sin(frame*.11)*45,-13+Math.cos(frame*.08)*12,p.centerZ()+Math.cos(frame*.13)*45);
    long alloc=WavePipelineBenchmarkTest.allocated(),start=System.nanoTime();var data=reference(plan,p,c,time,coverage,eye,arena,ib);long oldNs=System.nanoTime()-start,oldAlloc=WavePipelineBenchmarkTest.allocated()-alloc,last=plan.indexRevision;alloc=WavePipelineBenchmarkTest.allocated();start=System.nanoTime();plan.frame(p,c,time,coverage,eye.x,eye.y,eye.z,CloudMeshPlan.ALL);long ns=System.nanoTime()-start,newAlloc=WavePipelineBenchmarkTest.allocated()-alloc;
    try(data){equal(data,plan);verified+=plan.count*4;csv.append(geometry.sideBlocks()+","+seed+","+frame+","+time+","+coverage+","+oldNs+","+ns+","+oldAlloc+","+newAlloc+","+plan.count+","+(data==null?0:data.vertexBuffer().remaining())+",0,"+(plan.parametersChanged?plan.parameters.length*4:0)+","+(last==plan.indexRevision?0:plan.indexBytes().remaining())+"\n");
     if(seed==319&&geometry==AnchorGeometry.CUBE_75&&frame>=48&&frame<80){String f="cloud-"+(frame-48);Files.write(out.resolve(f+"-reference.bin"),WaveNativeParityTest.bytes(data.vertexBuffer()));Files.write(out.resolve(f+"-reference-indices.bin"),WaveNativeParityTest.bytes(data.indexBuffer()));Files.write(out.resolve(f+"-template.bin"),WaveNativeParityTest.bytes(plan.vertices));Files.write(out.resolve(f+"-indices.bin"),WaveNativeParityTest.bytes(plan.indexBytes()));var params=ByteBuffer.allocate(plan.parameters.length*4).order(ByteOrder.nativeOrder());params.asFloatBuffer().put(plan.parameters);Files.write(out.resolve(f+"-parameters.bin"),params.array());Files.writeString(out.resolve(f+".json"),"{\"clouds\":"+plan.clouds.size()+",\"reference_index_bytes\":"+data.drawState().indexType().bytes+",\"index_bytes\":"+plan.indexType.bytes+",\"eye\":["+(eye.x-p.centerX())+","+(eye.y-c.anchorY())+","+(eye.z-p.centerZ())+"]}");}
    }
   }
   plan.frame(p,c,3000,.75,0,0,0,(x,y,z,X,Y,Z)->false);assertEquals(0,plan.count);assertEquals(0,plan.columnsTested);assertTrue(plan.culled>0);
   plan.frame(p,c,3001,.75,0,0,0,CloudMeshPlan.ALL);try(var data=reference(plan,p,c,3001,.75,new Vec3(0,0,0),arena,ib)){equal(data,plan);}
   long rev=plan.indexRevision,params=plan.parameterRevision;plan.frame(p,c,3001,.75,0,0,0,CloudMeshPlan.ALL);assertEquals(rev,plan.indexRevision);assertEquals(params,plan.parameterRevision);
  }
  Files.writeString(out.resolve("cloud-cpu-raw.csv"),csv);System.out.println("CLOUD_ANIMATED_VERTEX_PARITY="+verified+"; 2160 temporal frames, byte-exact coordinates/colour and native transparent ordering; CPU kernels, not FPS.");
 }
}
