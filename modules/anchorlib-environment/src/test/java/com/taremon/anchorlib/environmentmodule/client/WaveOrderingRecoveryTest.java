package com.taremon.anchorlib.environmentmodule.client;
import static org.junit.jupiter.api.Assertions.*;
import it.unimi.dsi.fastutil.ints.IntArrays;
import java.nio.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaveOrderingRecoveryTest {
 private static ByteBuffer vertices(float[] centers){
  var b=ByteBuffer.allocateDirect(centers.length*112).order(ByteOrder.nativeOrder());
  for(int q=0;q<centers.length;q++)for(int v=0;v<4;v++)b.putFloat(q*112+v*28,centers[q]);
  return b;
 }
 private static int[] actual(WaveQuadOrder q,int count)throws Exception{
  var f=WaveQuadOrder.class.getDeclaredField("order");f.setAccessible(true);return Arrays.copyOf((int[])f.get(q),count);
 }
 private static void equalToOriginal(WaveQuadOrder q,float[] centers,float camera)throws Exception{
  var expected=new int[centers.length];var distances=new float[centers.length];
  for(int i=0;i<centers.length;i++){expected[i]=i;float delta=centers[i]-camera;distances[i]=delta*delta;}
  IntArrays.quickSort(expected,0,expected.length,(a,b)->Float.compare(distances[b],distances[a]));
  assertArrayEquals(expected,actual(q,centers.length));
 }
 @Test void animatedGeometryReusesOnlyAnAlreadyUniqueOrderAndKeepsOriginalTieOrder()throws Exception{
  var q=new WaveQuadOrder();float[] centers=new float[40];
  for(int frame=0;frame<100;frame++){
   for(int n=0;n<centers.length;n++)centers[n]=n+.001f*frame;
   q.geometry(vertices(centers),centers.length*4,-2,0,0);equalToOriginal(q,centers,-2);
  }
  assertEquals(1,q.geometrySorts);assertEquals(99,q.reusedGeometryOrders);
  Arrays.fill(centers,3);
  for(int frame=0;frame<4;frame++){
   q.geometry(vertices(centers),centers.length*4,-2,0,0);equalToOriginal(q,centers,-2);
  }
  assertEquals(5,q.geometrySorts,"Equal distances must retain the original quicksort permutation");
  assertEquals(99,q.reusedGeometryOrders);
 }
 @Test void cameraCrossingsReorderedGeometryAndCountChangesStayExactlyEquivalent()throws Exception{
  var q=new WaveQuadOrder();var random=new Random(8203);
  for(int frame=0;frame<180;frame++){
   float[] centers=new float[frame%3==0?48:40];
   for(int n=0;n<centers.length;n++)centers[n]=frame%4==0?random.nextInt(8):random.nextFloat()*40-20;
   float camera=random.nextFloat()*60-30;
   q.geometry(vertices(centers),centers.length*4,camera,0,0);equalToOriginal(q,centers,camera);
  }
 }

 @Test void productionCoastSampleReportsActualSortReuse(){
  try(var f=new WavePipelineBenchmarkTest.Fixture(75,"coast_foam",true)) {
   int frames=0;
   for(int n=0;n<32;n++)try(var mesh=f.frame(2500+n/3.,.25,.5,true,12.125f,-26.25f,18.375f,true)) {
    if(mesh!=null)frames++;
   }
   assertTrue(frames>0 && f.quadOrder.geometrySorts+f.quadOrder.reusedGeometryOrders>0);
   System.out.println("REPORTS2_WAVE_COAST frames="+frames+" sorts="+f.quadOrder.geometrySorts+" reused="+f.quadOrder.reusedGeometryOrders+" quads="+f.quadOrder.count());
  }
 }
}
