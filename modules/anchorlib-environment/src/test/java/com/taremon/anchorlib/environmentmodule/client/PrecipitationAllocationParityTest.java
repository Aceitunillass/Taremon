package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import java.nio.*;
import java.nio.file.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class PrecipitationAllocationParityTest {
 @BeforeAll static void bootstrap(){WeatherBufferLifecycleTest.bootstrap();}
 static byte[] frame(boolean original,int frame,ByteBufferBuilder storage){var b=new BufferBuilder(storage,VertexFormat.Mode.QUADS,DefaultVertexFormat.PARTICLE);var pose=new PoseStack();pose.translate(-2.1,.3,1.7);var right=new Vec3(Math.cos(frame*.1),0,Math.sin(frame*.1));var up=new Vec3(.01,.96,.03);for(int sample=0;sample<64;sample++){double x=sample%8-4.2,z=sample/8-4.1,low=.1+sample%3*.2,high=8.3;boolean snow=sample%3==0;java.util.function.Predicate<Vec3> permitted=p->p.x>-5.1&&p.z<5.2;
   if(original)ReferenceWeatherRenderer3244.precipitationParticles(pose,b,x,z,low,high,.8f,snow,frame/3.,sample,15728640,right,up,Math.sin(frame*.02),Math.cos(frame*.03),permitted);
   else LocalWeatherRenderer.precipitationParticles(pose,b,x,z,low,high,.8f,snow,frame/3.,sample,15728640,right,up,Math.sin(frame*.02),Math.cos(frame*.03),permitted);
  }try(var data=b.buildOrThrow()){var raw=data.vertexBuffer();byte[] result=new byte[raw.remaining()];raw.get(result);return result;}}
 @Test void everyVertexAndAttributeMatchesForContinuousRainSnowAndCameraMotion()throws Exception{
  var thread=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();var csv=new StringBuilder("frame,baseline_ns,optimized_ns,baseline_allocated_bytes,optimized_allocated_bytes,vertex_bytes\n");
  try(var a=new ByteBufferBuilder(131072);var b=new ByteBufferBuilder(131072)){
   for(int f=0;f<240;f++){long allocated=thread.getThreadAllocatedBytes(Thread.currentThread().threadId()),start=System.nanoTime();var old=frame(true,f,a);long oldTime=System.nanoTime()-start,oldAllocated=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-allocated;
    allocated=thread.getThreadAllocatedBytes(Thread.currentThread().threadId());start=System.nanoTime();var next=frame(false,f,b);long nextTime=System.nanoTime()-start,nextAllocated=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-allocated;assertArrayEquals(old,next,"weather frame "+f);if(f>=60)csv.append(f+","+oldTime+","+nextTime+","+oldAllocated+","+nextAllocated+","+old.length+"\n");
   }
  }var out=Path.of("build/validation/beta3245");Files.createDirectories(out);Files.writeString(out.resolve("precipitation.csv"),csv);
 }
}
