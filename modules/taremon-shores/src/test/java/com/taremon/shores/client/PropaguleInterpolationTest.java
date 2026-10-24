package com.taremon.shores.client;
import com.taremon.shores.biology.*;
import java.util.*;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class PropaguleInterpolationTest {
 private static BiologyNetwork.Cell cell(int index,float x){return new BiologyNetwork.Cell(index,1,1,42,0,1,0,0,0,0,1,1,1,List.of(new BiologyNetwork.Individual(new UUID(1,2),(byte)2,42,x,0,0,(byte)1,.5f,1)));}
 @Test void fractionalFramesDoNotWaitForFiveTickMeshUpdates(){var view=new BiologyClient.View();view.cells.put(0,cell(0,1));view.beginBlend(0,cell(0,0));assertEquals(.05,view.visible(0,1).individuals().getFirst().x(),1e-6);assertEquals(.0625,view.visible(0,1.25).individuals().getFirst().x(),1e-6);assertNotEquals(BiologyVisuals.visualSignature(view.visible(0,1)),BiologyVisuals.visualSignature(view.visible(0,1.25)));assertEquals(1,view.visible(0,20).individuals().getFirst().x(),1e-6);}
 @Test void crossingACellRetainsItsUuidAndInterpolatesFromItsPreviousCell(){var view=new BiologyClient.View();var old=cell(0,2.9f).individuals().getFirst();view.movingPrevious.put(old.id(),old);view.cells.put(1,cell(1,3.1f));view.beginBlend(1,null);var shown=view.visible(1,10).individuals().getFirst();assertEquals(old.id(),shown.id());assertEquals(3,shown.x(),1e-6);}
 @Test void unrelatedMovingOrganismDoesNotAllocateStaticCellEachFrame(){
   var v=new BiologyClient.View();
   var staticAlga=new BiologyNetwork.Individual(new UUID(3,4),(byte)0,7,1,0,0,(byte)1,1,1,(byte)6,1,(byte)3,3);
   var c=new BiologyNetwork.Cell(4,1,1,7,.5f,1,0,0,0,0,1,1,1,List.of(staticAlga));
   v.cells.put(4,c);
   v.movingPrevious.put(new UUID(8,9),cell(0,2.9f).individuals().getFirst());
   for(double t=0;t<19;t+=.125)assertSame(c,v.visible(4,t));
 }
 @Test void activeInterpolationStopsButItsFinalFrameIsStillSubmitted() throws Exception {
   var v=new BiologyClient.View();v.cells.put(0,cell(0,1));v.beginBlend(0,cell(0,0));
   v.loadedCells.add(0);
   var moving=BiologyClient.View.class.getDeclaredField("movingCells");moving.setAccessible(true);
   ((java.util.Set<Integer>)moving.get(v)).add(0);
   assertTrue(v.hasActiveMotionInterpolation(19.75));assertFalse(v.hasActiveMotionInterpolation(20));
   var renderer=new BiologyRenderer();
   var clock=BiologyRenderer.class.getDeclaredField("evaluatedRenderClock");clock.setAccessible(true);
   clock.setDouble(renderer,19.75);assertTrue(renderer.needsMotionFrame(v,20.25));
   clock.setDouble(renderer,20.25);assertFalse(renderer.needsMotionFrame(v,20.5));
 }
}
