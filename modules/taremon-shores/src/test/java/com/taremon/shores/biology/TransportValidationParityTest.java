package com.taremon.shores.biology;
import com.taremon.anchorlib.biology.environment.ConservativeTransport;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class TransportValidationParityTest {
 static final class Pools implements ConservativeTransport.Pools {
  final double[][] mass=new double[256][4],flow=new double[256][3];final boolean[] wet=new boolean[256];final boolean memoized;final TransportValidationCache memo;long world,waterCalls,edgeCalls;
  Pools(boolean cached){memoized=cached;var random=new Random(7349);for(int i=0;i<256;i++){wet[i]=true;for(int q=0;q<4;q++)mass[i][q]=1+random.nextDouble()*30;for(int a=0;a<3;a++)flow[i][a]=random.nextDouble()-.5;}memo=new TransportValidationCache(this::waterNow,this::edgeNow);}
  boolean waterNow(int i){waterCalls++;return i>=0&&i<256&&wet[i];}
  int edgeNow(int i,int f){edgeCalls++;int to=i+(f%2==0?-1:1)*(f/2==0?1:f/2==1?16:32);return aquatic(to)?to:-1;}
  public int activeCount(){return 256;}public int activeIndex(int i){return i;}public boolean aquatic(int i){return memoized?memo.aquatic(i):waterNow(i);}public int neighbor(int i,int f){return memoized?memo.neighbor(i,f):edgeNow(i,f);}public double amount(int i,int q){return mass[i][q];}public double flow(int i,int axis){return flow[i][axis];}public boolean settling(){return true;}public long worldTick(){return world;}
  public double transfer(int from,int to,int q,double wanted){double paid=Math.min(wanted,mass[from][q]);mass[from][q]-=paid;mass[to][q]+=paid;return paid;}
 }
 @Test void changingTopologyPauseAndAccelerationKeepAllTransfersAndBitsIdentical(){var a=new Pools(false);var b=new Pools(true);var x=new ConservativeTransport(256);var y=new ConservativeTransport(256);long ticks=0;for(int world=0;world<1200;world++){
  boolean running=world%137>11;ticks+=running?(world%3==0?3:1):0;a.world=b.world=world;int changed=world%256;a.wet[changed]=b.wet[changed]=world%11!=0;
  b.memo.begin();try{x.tick(ticks,running,a,73);y.tick(ticks,running,b,73);}finally{b.memo.end();}
  assertEquals(x.processed(),y.processed());assertEquals(x.cycles(),y.cycles());for(int i=0;i<256;i++)for(int q=0;q<4;q++){assertEquals(Double.doubleToLongBits(a.mass[i][q]),Double.doubleToLongBits(b.mass[i][q]));assertEquals(Double.doubleToLongBits(x.incoming(i,q)),Double.doubleToLongBits(y.incoming(i,q)));assertEquals(Double.doubleToLongBits(x.outgoing(i,q)),Double.doubleToLongBits(y.outgoing(i,q)));}
 }assertTrue(b.waterCalls<a.waterCalls/2);assertTrue(b.edgeCalls<a.edgeCalls);System.out.println("TRANSPORT_VALIDATION before_water="+a.waterCalls+" after_water="+b.waterCalls+" before_edge="+a.edgeCalls+" after_edge="+b.edgeCalls);}
 @Test void cacheIsNotUsedAcrossAnOperationBoundary(){boolean[] water={true};var cache=new TransportValidationCache(i->water[0],(i,f)->water[0]?1:-1);cache.begin();assertTrue(cache.aquatic(0));assertEquals(1,cache.neighbor(0,0));cache.end();water[0]=false;assertFalse(cache.aquatic(0));cache.begin();assertFalse(cache.aquatic(0));assertEquals(-1,cache.neighbor(0,0));cache.end();}
}
