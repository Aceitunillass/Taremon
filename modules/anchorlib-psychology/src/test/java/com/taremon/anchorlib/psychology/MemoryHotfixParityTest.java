package com.taremon.anchorlib.psychology;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MemoryHotfixParityTest {
 @Test void randomEventsReadsRewindsAndLoadsMatchOriginalExactly(){
  var a=new ExperienceMemory(128,MemoryDecayPolicy.exponential(700));var b=new ReferenceExperienceMemory014(128,MemoryDecayPolicy.exponential(700));var random=new Random(15);long now=0;
  for(int i=0;i<12000;i++){now+=random.nextInt(12);var key=new MemoryKey(i%3==0?"ENCOUNTER_DANGER":"SAFE_ENCOUNTER","peer"+random.nextInt(160));long when=i%17==0?now-5000:now;var event=new ExperienceEvent(key,new MemoryStrength(random.nextDouble()*2-1),when);var rule=LearningRule.bounded(.025);a.observe(event,rule);b.observe(event,rule);for(int n=0;n<3;n++){assertEquals(b.strength(key,now),a.strength(key,now));assertEquals(b.strength(key,now-7),a.strength(key,now-7));}if(i%53==0){a.forget(key);b.forget(key);}if(i%107==0){a.load(b.save());b.load(b.save());}assertEquals(b.entries(),a.entries());assertEquals(b.inspectionRevision(),a.inspectionRevision());assertEquals(b.save(),a.save());}
 }
 @Test void repeatedReadsDoNotRescanAllMemoriesAtTheSameTime(){
  int[] calls={0};var m=new ExperienceMemory(128,age->{calls[0]++;return 1;});for(int i=0;i<128;i++)m.observe(new ExperienceEvent(new MemoryKey("SAFE_ENCOUNTER","p"+i),new MemoryStrength(.5),0),LearningRule.bounded(1));calls[0]=0;
  for(int i=0;i<1000;i++){m.strength(new MemoryKey("SAFE_ENCOUNTER","p"+(i%128)),3000);m.observe(new ExperienceEvent(new MemoryKey("SAFE_ENCOUNTER","p"+(i%128)),new MemoryStrength(.5),3000),LearningRule.bounded(.025));}
  assertEquals(2128,calls[0]);assertEquals(128,m.size());
 }
 @Test void localPerceptionReadBatchKeepsResultsAndMeasuresAllocation() throws Exception {
  var thread=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
  var csv=new StringBuilder("observers,neighbors,reference_ns,current_ns,reference_allocated_bytes,current_allocated_bytes\n");
  for(int count:new int[]{0,100,300,600,800,1000}){
   var current=new ArrayList<ExperienceMemory>();var original=new ArrayList<ReferenceExperienceMemory014>();
   var keys=new ArrayList<MemoryKey>();for(int n=0;n<128;n++)keys.add(new MemoryKey("SAFE_ENCOUNTER","peer"+n));
   for(int i=0;i<count;i++){var a=new ExperienceMemory(128,MemoryDecayPolicy.exponential(700));var b=new ReferenceExperienceMemory014(128,MemoryDecayPolicy.exponential(700));for(var key:keys){var event=new ExperienceEvent(key,new MemoryStrength(.5),0);a.observe(event,LearningRule.bounded(1));b.observe(event,LearningRule.bounded(1));}current.add(a);original.add(b);}
   double before=0,after=0;long id=Thread.currentThread().threadId();long allocation=thread.getThreadAllocatedBytes(id),start=System.nanoTime();for(var memory:original)for(var key:keys)before+=memory.strength(key,3000);long oldNanos=System.nanoTime()-start,oldBytes=thread.getThreadAllocatedBytes(id)-allocation;
   allocation=thread.getThreadAllocatedBytes(id);start=System.nanoTime();for(var memory:current)for(var key:keys)after+=memory.strength(key,3000);long newNanos=System.nanoTime()-start,newBytes=thread.getThreadAllocatedBytes(id)-allocation;
   assertEquals(before,after);for(int i=0;i<count;i++)assertEquals(original.get(i).save(),current.get(i).save());csv.append(count+",128,"+oldNanos+","+newNanos+","+oldBytes+","+newBytes+"\n");
  }
  var path=java.nio.file.Path.of("build/validation/015/memory-read-batch.csv");java.nio.file.Files.createDirectories(path.getParent());java.nio.file.Files.writeString(path,csv);System.out.println("MEMORY_COMPONENT_BENCH\n"+csv);
 }
}
