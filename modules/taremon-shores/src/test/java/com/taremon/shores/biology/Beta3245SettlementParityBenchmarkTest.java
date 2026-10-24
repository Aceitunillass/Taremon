package com.taremon.shores.biology;
import com.taremon.anchorlib.environment.*;
import java.util.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Beta3245SettlementParityBenchmarkTest {
 static final class Work {long candidates,shapes;}
 static boolean free(Collection<SessileOrganism> organisms,SessileQuery query,BiologyLayout.Bounds body,AnchorGeometry geometry,UUID ignore,Work work){
  for(var o:query==null?organisms:query.candidates(body)){work.candidates++;if(o.id.equals(ignore)||Math.abs(o.x-(body.x0()+body.x1())*.5)>4||Math.abs(o.y-(body.y0()+body.y1())*.5)>4||Math.abs(o.z-(body.z0()+body.z1())*.5)>4)continue;
   if(o.kind==SessileOrganism.Kind.MACROALGAE){if(body.intersects(BiologyLayout.Bounds.of(BiologyVisuals.orient(new float[]{-.5f,0,-.5f,.5f,1,.5f},o.face,(float)o.x,(float)o.y,(float)o.z))))return false;}
   else{List<BiologyLayout.Bounds> shape;if(query!=null)shape=query.bounds(o,geometry);else{work.shapes++;var v=new BiologyNetwork.Individual(o.id,(byte)1,o.visualSeed,(float)o.x,(float)o.y,(float)o.z,(byte)o.face,(float)o.biomass,1);var cell=new BiologyNetwork.Cell(geometry.index(o.cellKey),0,0,0,0,0,0,0,0,0,0,0,0,List.of(v)).inGeometry(geometry);shape=BiologyLayout.solid(cell,List::of);}if(shape.stream().anyMatch(body::intersects))return false;}
  }return true;
 }
 @Test void broadPhaseAndScopedShapesKeepClearanceAnswersAndCandidateOrder()throws Exception{
  var g=AnchorGeometry.CUBE_93;var organisms=new ArrayList<SessileOrganism>();var random=new Random(3244);for(int i=0;i<512;i++){int x=random.nextInt(25)-12,y=random.nextInt(25)-12,z=random.nextInt(25)-12;var o=new SessileOrganism(new UUID(24,i),i,CellKey3D.pack(x,y,z),i,i%3==0?SessileOrganism.Kind.MACROALGAE:SessileOrganism.Kind.CORAL);o.x=x*3+.2;o.y=y*3;o.z=z*3+.1;o.face=i%6;o.biomass=1+i%12;organisms.add(o);}
  var bodies=new ArrayList<BiologyLayout.Bounds>();for(int i=0;i<256;i++){var o=organisms.get(i%32);double x=o.x+random.nextDouble()*8-4,y=o.y+random.nextDouble()*8-4,z=o.z+random.nextDouble()*8-4;bodies.add(new BiologyLayout.Bounds(x-.25,y-.25,z-.25,x+.25,y+.25,z+.25));}
  var thread=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();var csv=new StringBuilder("batch,baseline_ns,optimized_ns,baseline_allocated_bytes,optimized_allocated_bytes,baseline_candidate_visits,optimized_candidate_visits,baseline_shape_builds,optimized_shape_builds\n");
  for(int batch=0;batch<50;batch++){
   var oldWork=new Work();var newWork=new Work();var answers=new boolean[bodies.size()];long bytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId()),start=System.nanoTime();for(int i=0;i<bodies.size();i++)answers[i]=free(organisms,null,bodies.get(i),g,organisms.get(i%128).id,oldWork);long oldNs=System.nanoTime()-start,oldBytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-bytes;
   bytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId());start=System.nanoTime();var query=new SessileQuery(organisms);var actual=new boolean[bodies.size()];for(int i=0;i<bodies.size();i++)actual[i]=free(organisms,query,bodies.get(i),g,organisms.get(i%128).id,newWork);long nextNs=System.nanoTime()-start,nextBytes=thread.getThreadAllocatedBytes(Thread.currentThread().threadId())-bytes;assertArrayEquals(answers,actual);assertTrue(newWork.candidates<oldWork.candidates);assertTrue(query.shapeBuilds<oldWork.shapes);
   if(batch>=10)csv.append(batch+","+oldNs+","+nextNs+","+oldBytes+","+nextBytes+","+oldWork.candidates+","+newWork.candidates+","+oldWork.shapes+","+query.shapeBuilds+"\n");
  }var out=Path.of("build/validation/beta3245");Files.createDirectories(out);Files.writeString(out.resolve("settlement.csv"),csv);
 }
}
