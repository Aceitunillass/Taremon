package com.taremon.anchorlib.environmentmodule.field;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.client.DepthOptics;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class VisualOptics018Test {
 @Test void preparationWaitsForRealSurveyBudgetAndKeepsSeparateWaterBodiesByLayer(){
  var geometry=new AnchorGeometry(AnchorShape.CUBE,3,1);var optics=new VisualOptics(geometry);var surveyed=new HashSet<Long>();int[] budget={0};int ticks=0;
  while(!optics.ready()){
   budget[0]=2;ticks++;assertTrue(ticks<=5);
   boolean ready=optics.prepare(key->{long column=CellKey3D.pack(CellKey3D.x(key),0,CellKey3D.z(key));if(!surveyed.contains(column)){if(budget[0]==0)return null;budget[0]--;surveyed.add(column);}return new WaterBodyProfile(10+CellKey3D.y(key)*3,5,1,0);});assertEquals(optics.ready(),ready);
  }
  assertEquals(5,ticks);assertEquals(1,optics.progress());float[] data=optics.values();for(int i=0;i<geometry.cellCount();i++)assertEquals(10+3*CellKey3D.y(geometry.keyAtIndex(i)),data[i*2]);data[0]=-100;assertNotEquals(-100,optics.values()[0]);
 }
 @Test void unrelatedChunkLoadsDoNotInvalidateThePreparedWaterSurface(){int[] reads={0};var sampler=new CellSampler(){public boolean loaded(long k){return true;}public CellSources scan(long k){return null;}public long worldTick(){return 100;}public boolean raining(){return false;}public double surface(long k){reads[0]++;return 64;}};var grid=new MarineCellGrid(new GridScope("test:optics",UUID.randomUUID()),0,0,0,new AnchorGeometry(AnchorShape.CUBE,3,1));var env=new MarineEnvironment(grid,sampler);assertEquals(64,env.surface(0));assertEquals(1,reads[0]);env.invalidateChunk(100,100);assertEquals(64,env.surface(0));assertEquals(1,reads[0]);env.invalidateChunk(0,0);assertEquals(64,env.surface(0));assertEquals(2,reads[0]);}
 @Test void unknownWaterIsPreservedWithoutInventingASurface(){var o=new VisualOptics(new AnchorGeometry(AnchorShape.CUBE,3,0));assertTrue(o.prepare(k->WaterBodyProfile.UNKNOWN));assertTrue(Float.isNaN(o.values()[0]));assertEquals(0,DepthOptics.darkness(Double.NaN,1));}
 @Test void darknessIsContinuousMonotonicAndDeepVisibilityIsAboutOneBlock(){float oldDark=-1,oldFar=100;for(double d=0;d<=96;d+=.03){float dark=DepthOptics.darkness(d,1),far=DepthOptics.far(d);assertTrue(dark>=oldDark-1e-7&&dark<=1);assertTrue(far<=oldFar+1e-6&&far>=1.25);oldDark=dark;oldFar=far;}assertEquals(0,DepthOptics.darkness(0,1));assertTrue(DepthOptics.darkness(48,1)>.99);assertTrue(DepthOptics.far(48)<1.3);}
}
