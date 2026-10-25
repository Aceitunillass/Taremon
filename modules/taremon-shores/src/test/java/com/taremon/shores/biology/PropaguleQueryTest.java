package com.taremon.shores.biology;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class PropaguleQueryTest {
 private static final BlockPos ORIGIN=new BlockPos(88000,-64,-88000);
 private static SessilePropagule p(int id,double x,double y,double z){return new SessilePropagule(new UUID(0,id),new UUID(1,id),SessileOrganism.Kind.MACROALGAE,id,0,x,y,z,.1);}
 private static boolean naive(List<SessilePropagule> ps,AABB world,UUID ignore){
  for(var p:ps)if(!p.id.equals(ignore)&&world.intersects(new AABB(ORIGIN.getX()+p.x-.25,ORIGIN.getY()+p.y-.25,ORIGIN.getZ()+p.z-.25,ORIGIN.getX()+p.x+.25,ORIGIN.getY()+p.y+.25,ORIGIN.getZ()+p.z+.25)))return true;
  return false;
 }
 @Test void localQueriesMatchTheOriginalPredicateAtRandomAndExactBoundaries(){
  var random=new Random(8202);var ps=new ArrayList<SessilePropagule>();
  for(int n=0;n<10000;n++)ps.add(p(n,random.nextDouble()*74-37,random.nextDouble()*74-37,random.nextDouble()*74-37));
  ps.add(p(10001,4,0,-4));var q=new PropaguleQuery(ps,ORIGIN);
  for(int n=0;n<1000;n++){
   double x=random.nextDouble()*80-40,y=random.nextDouble()*80-40,z=random.nextDouble()*80-40;
   var b=new AABB(x,y,z,x+.5,y+.5,z+.5).move(ORIGIN.getX(),ORIGIN.getY(),ORIGIN.getZ());
   var ignore=n%2==0?ps.get(n).id:null;
   assertEquals(naive(ps,b,ignore),q.intersects(b,ignore));
  }
  for(double edge:new double[]{3.5,3.75,Math.nextDown(3.75),Math.nextUp(3.75),4.25,Math.nextDown(4.25),Math.nextUp(4.25)}){
   var b=new AABB(edge,0,-4,edge+.25,.25,-3.75).move(ORIGIN.getX(),ORIGIN.getY(),ORIGIN.getZ());
   assertEquals(naive(ps,b,null),q.intersects(b,null));
  }
  assertEquals(ps.size(),q.indexedOrganisms,"One immutable index per read-only operation");
  assertTrue(q.candidateVisits<1000000,"Repeated route samples must use local buckets, rather than scan all ten thousand propagules");
  System.out.println("REPORTS2_PROPAGULE_QUERY indexed="+q.indexedOrganisms+" localCandidateVisits="+q.candidateVisits+" originalUpperBound="+(1007L*ps.size()));
 }
 @Test void touchingFacesIgnoreIdentityAndNewOperationAfterMovementRetainTheirContracts(){
  var p=p(1,0,0,0);var ps=List.of(p);var q=new PropaguleQuery(ps,ORIGIN);
  var body=new AABB(-.25,-.25,-.25,.25,.25,.25).move(ORIGIN.getX(),ORIGIN.getY(),ORIGIN.getZ());
  assertFalse(q.intersects(body,p.id));assertTrue(q.intersects(body,null));
  assertFalse(q.intersects(body.move(.5,0,0),null),"Touching boundaries do not intersect");
  p.x=3;var next=new PropaguleQuery(ps,ORIGIN);
  assertFalse(next.intersects(body,null));assertTrue(next.intersects(body.move(3,0,0),null));
 }
 @Test void invalidOrVeryLargeCoordinatesUseTheExactFallback(){
  var ps=List.of(p(1,Double.NaN,0,0),p(2,0,0,0));var q=new PropaguleQuery(ps,ORIGIN);
  var b=new AABB(-1,-1,-1,1,1,1).move(ORIGIN.getX(),ORIGIN.getY(),ORIGIN.getZ());
  var huge=new AABB(-1e8,-1e8,-1e8,1e8,1e8,1e8);
  for(int n=0;n<5;n++) {
   assertEquals(naive(ps,b,null),q.intersects(b,null));
   assertEquals(naive(ps,huge,null),q.intersects(huge,null));
  }
 }
 @Test void shortSegmentsAvoidIndexConstructionAndLongSearchesAmortizeIt(){
  var ps=new ArrayList<SessilePropagule>();for(int n=0;n<100;n++)ps.add(p(n,n,0,0));
  var query=new PropaguleQuery(ps,ORIGIN);
  var far=new AABB(-10,-10,-10,-9,-9,-9).move(ORIGIN.getX(),ORIGIN.getY(),ORIGIN.getZ());
  for(int n=0;n<3;n++)assertFalse(query.intersects(far,null));
  assertEquals(0,query.indexedOrganisms,"Three isolated route samples never construct the broad phase");
  assertFalse(query.intersects(far,null));assertEquals(ps.size(),query.indexedOrganisms);
 }
}
