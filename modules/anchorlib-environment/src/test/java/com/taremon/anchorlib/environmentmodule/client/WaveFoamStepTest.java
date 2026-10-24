package com.taremon.anchorlib.environmentmodule.client;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class WaveFoamStepTest {
 @Test void visibleShoreLayersHaveTwoPixelThicknessAfterGroundClipping(){
  double base=63+8./9-.001;assertTrue(base+.125-64<.02,"Old clipped tip was a fraction of one pixel");assertEquals(64,WaveVisualShape.washTop(base,.125,64));assertEquals(64.125,WaveVisualShape.washTop(base,.25,64));
  for(int i=0;i<24;i++){double top=WaveVisualShape.washTop(base,i*.125,64);assertEquals(Math.rint((top-64)*8),(top-64)*8,1e-9);}
  assertEquals(64.125,WaveVisualShape.washTop(63.999,.125,64));assertEquals(base+.125,WaveVisualShape.washTop(base,.125,base),1e-9);
 }
 @Test void curvedFrontUsesEveryExposedSideInsteadOfTheRememberedOriginDirection()throws Exception{
  var field=WaveRenderer.class.getDeclaredField("queries");field.setAccessible(true);var q=(FrameWaveQueries)field.get(null);q.clear();q.begin(new FrameWaveQueriesTest.World(),true);
  var volume=Class.forName(WaveRenderer.class.getName()+"$Volume");var draw=Class.forName(WaveRenderer.class.getName()+"$WashDraw");var wash=Class.forName(WaveRenderer.class.getName()+"$Wash");var vc=volume.getDeclaredConstructor(double.class,double.class);vc.setAccessible(true);var dc=draw.getDeclaredConstructor(double.class,double.class,int.class,int.class,int.class);dc.setAccessible(true);var wc=wash.getDeclaredConstructor(double.class,double.class,double.class,int.class,int.class,int.class,int.class);wc.setAccessible(true);
  var method=WaveRenderer.class.getDeclaredMethod("foam",it.unimi.dsi.fastutil.longs.Long2ObjectMap.class,Map.class,BlockPos.class,draw);method.setAccessible(true);var p=new BlockPos(0,64,0);var neighbours=new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Object>();var films=Map.of(p,wc.newInstance(64d,.125,.125,0xff336699,0,1,0));
  try{neighbours.put(p.east().atY(0).asLong(),vc.newInstance(64d,65d));assertEquals(true,method.invoke(null,neighbours,films,p,dc.newInstance(64d,64.125,0,0,15)),"East is covered, but the curved front has other exposed sides");
   for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL)neighbours.put(p.relative(d).atY(0).asLong(),vc.newInstance(64d,65d));assertEquals(false,method.invoke(null,neighbours,films,p,dc.newInstance(64d,64.125,0,0,15)));neighbours.clear();assertEquals(false,method.invoke(null,neighbours,films,p,dc.newInstance(64d,64.25,0,0,15)));assertEquals(false,method.invoke(null,neighbours,films,p,dc.newInstance(64d,64.125,0,0,0)));
  }finally{q.clear();}
 }
}
