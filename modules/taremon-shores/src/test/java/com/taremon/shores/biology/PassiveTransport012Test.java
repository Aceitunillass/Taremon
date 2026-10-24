package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.biology.environment.ConservativeTransport;
class PassiveTransport012Test {
 static final class Pools implements ConservativeTransport.Pools {
  final double[][] mass={{10,8,6,4},{0,0,0,0}};boolean connected=true;long world;
  public int activeCount(){return 2;}public int activeIndex(int c){return c;}public boolean aquatic(int i){return i>=0&&i<2;}public int neighbor(int i,int f){return connected&&(i==0&&f==1||i==1&&f==0)?1-i:-1;}public double amount(int i,int q){return mass[i][q];}public double flow(int i,int axis){return 0;}public boolean settling(){return false;}public long worldTick(){return world;}public long minimumWorldPeriod(){return 1;}public double dispersion(int i){return .003;}public int workLimit(){return 640;}public double transfer(int f,int t,int q,double n){double paid=Math.min(n,mass[f][q]);mass[f][q]-=paid;mass[t][q]+=paid;return paid;}
 }
 void run(ConservativeTransport s,Pools p){for(int t=0;t<90;t++){p.world=t;s.tick(t,true,p,640);}}
 @Test void allFourStocksDisperseWithoutVoluntaryRestGates(){var p=new Pools();var s=new ConservativeTransport(2);run(s,p);for(int q=0;q<4;q++){assertTrue(p.mass[1][q]>0);assertEquals(10-q*2,p.mass[0][q]+p.mass[1][q],1e-12);}}
 @Test void disconnectedWaterCannotExchange(){var p=new Pools();p.connected=false;run(new ConservativeTransport(2),p);for(int q=0;q<4;q++)assertEquals(0,p.mass[1][q]);}
 @Test void pauseFreezesTheWholeTransport(){var p=new Pools();var s=new ConservativeTransport(2);for(int t=0;t<300;t++){p.world=t;s.tick(t,false,p,640);}assertEquals(0,s.cycles());assertEquals(0,p.mass[1][0]);}
 @Test void consumedStockCannotBeReusedByStaleFlux(){var p=new Pools();var s=new ConservativeTransport(2);s.tick(0,true,p,2);p.world=80;s.tick(80,true,p,2);p.world=81;s.tick(81,true,p,2);p.mass[0][0]=0;p.world=82;s.tick(82,true,p,2);assertEquals(0,p.mass[1][0]);}
}
