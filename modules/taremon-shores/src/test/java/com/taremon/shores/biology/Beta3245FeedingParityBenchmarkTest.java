package com.taremon.shores.biology;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.environment.AnchorGeometry;
import java.util.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Beta3245FeedingParityBenchmarkTest {
 static BiologyStore store(){var s=new BiologyStore(new UUID(12,13),AnchorGeometry.CUBE_75);var c=s.cell(0);c.known=c.aquatic=true;for(int n=0;n<4;n++)s.spawn(0,SessileOrganism.Kind.MACROALGAE);return s;}
 static void fill(BiologyStore s,int i){var c=s.cell(0);c.phyto=i%4==0?0:24;c.zoo=i%5==0?0:24;c.detritus=i%3==0?0:24;c.abiotic=.5;for(var o:s.at(0))o.biomass=10;}
 @Test void realProportionalMealsAndPaidStocksRemainBitIdentical()throws Exception{
  var a=store();var b=store();var oldRequests=new ArrayList<ReferenceLocalFeeding3244.FilterRequest>();var requests=new ArrayList<LocalFeeding.FilterRequest>();
  for(var morph:new ShoreMorph[]{ShoreMorph.CLAM,ShoreMorph.MUSSEL,ShoreMorph.OYSTER,ShoreMorph.URCHIN,ShoreMorph.RAZOR_LIMPET,ShoreMorph.TURBAN_SNAIL,ShoreMorph.MUREX,ShoreMorph.HERMIT_CRAB,ShoreMorph.CHONKY_SHRIMP,ShoreMorph.SEA_SLUG})for(boolean larval:new boolean[]{false,true}){oldRequests.add(new ReferenceLocalFeeding3244.FilterRequest(morph,larval,.3));requests.add(new LocalFeeding.FilterRequest(morph,larval,.3));}
  var thread=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();var csv=new StringBuilder("batch,baseline_ns,optimized_ns,baseline_allocated_bytes,optimized_allocated_bytes\n");
  for(int batch=0;batch<400;batch++){
   fill(a,batch);fill(b,batch);long bytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId()),start=System.nanoTime();var old=ReferenceLocalFeeding3244.filterMeals(a,0,oldRequests);long oldNs=System.nanoTime()-start,oldBytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-bytes;
   bytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId());start=System.nanoTime();var next=LocalFeeding.filterMeals(b,0,requests);long nextNs=System.nanoTime()-start,nextBytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-bytes;
   for(int i=0;i<next.size();i++){assertEquals(Double.doubleToLongBits(old.get(i).mass()),Double.doubleToLongBits(next.get(i).mass()));assertEquals(Double.doubleToLongBits(old.get(i).nutrition()),Double.doubleToLongBits(next.get(i).nutrition()));assertEquals(Double.doubleToLongBits(old.get(i).assimilable()),Double.doubleToLongBits(next.get(i).assimilable()));}assertEquals(a.save(),b.save());
   if(batch>=100)csv.append(batch+","+oldNs+","+nextNs+","+oldBytes+","+nextBytes+"\n");
  }var out=Path.of("build/validation/beta3245");Files.createDirectories(out);Files.writeString(out.resolve("feeding.csv"),csv);
 }
}
