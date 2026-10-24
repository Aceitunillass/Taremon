package com.taremon.anchorlib.environmentmodule.client;

import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WaveColumnCompositionTest {
 private static final Class<?> V,D;
 private static final Constructor<?> VC,DC;
 private static final Method COMPOSE;
 static {try{
  V=Class.forName(WaveRenderer.class.getName()+"$Volume");D=Class.forName(WaveRenderer.class.getName()+"$WashDraw");
  VC=V.getDeclaredConstructor(double.class,double.class);DC=D.getDeclaredConstructor(double.class,double.class,int.class,int.class,int.class);VC.setAccessible(true);DC.setAccessible(true);
  COMPOSE=WaveRenderer.class.getDeclaredMethod("column",Long2ObjectMap.class,Map.class,Long2ObjectMap.class,BlockPos.class,V,D);COMPOSE.setAccessible(true);
 }catch(Exception e){throw new ExceptionInInitializerError(e);}}
 private static double value(Object record,String field)throws Exception{var f=record.getClass().getDeclaredField(field);f.setAccessible(true);return f.getDouble(record);}
 private record Contribution(BlockPos position,double floor,double top,int tint){}
 private static final class Frame {
  final Long2ObjectMap<Object> volumes=new Long2ObjectOpenHashMap<>();final Map<BlockPos,Object> rendered=new HashMap<>();final Long2ObjectMap<BlockPos> columns=new Long2ObjectOpenHashMap<>();
  void add(Contribution c,boolean visible)throws Exception{COMPOSE.invoke(null,volumes,rendered,columns,c.position,VC.newInstance(c.floor,c.top),visible?DC.newInstance(c.floor,c.top,c.tint,0xf000f0,15):null);}
 }
 @Test void overlappingLevelsProduceOneSurfaceAndOneNeighbourHeightRegardlessOfVisitOrder()throws Exception{
  var contributions=List.of(new Contribution(new BlockPos(-2,62,3),62.88,63.25,1),new Contribution(new BlockPos(-2,64,3),65,65.25,2),new Contribution(new BlockPos(-2,63,3),64,64.5,3));
  for(int seed=0;seed<12;seed++){var order=new ArrayList<>(contributions);Collections.shuffle(order,new Random(seed));var f=new Frame();for(var c:order)f.add(c,true);
   assertEquals(Set.of(new BlockPos(-2,64,3)),f.rendered.keySet());var draw=f.rendered.values().iterator().next();var volume=f.volumes.get(BlockPos.asLong(-2,0,3));assertEquals(62.88,value(draw,"floor"));assertEquals(65.25,value(draw,"top"));assertEquals(62.88,value(volume,"floor"));assertEquals(65.25,value(volume,"top"));
  }
 }
 @Test void equalHeightTieIsStableAndDifferentColumnsRemainIndependent()throws Exception{
  var low=new Contribution(new BlockPos(0,10,0),10,12,1);var high=new Contribution(new BlockPos(0,11,0),11,12,2);
  for(boolean reverse:new boolean[]{false,true}){var f=new Frame();f.add(reverse?high:low,true);f.add(reverse?low:high,true);f.add(new Contribution(new BlockPos(1,10,0),10,10.25,3),true);assertEquals(2,f.rendered.size());assertTrue(f.rendered.containsKey(high.position));assertEquals(2,f.volumes.size());}
 }
 @Test void culledFramesStillComposeTheHighestWaterVolumeWithoutGeneratingGeometry()throws Exception{
  var f=new Frame();f.add(new Contribution(new BlockPos(0,62,0),62,63,1),false);f.add(new Contribution(new BlockPos(0,64,0),64,65.125,2),false);assertTrue(f.rendered.isEmpty());assertTrue(f.columns.isEmpty());var volume=f.volumes.get(0L);assertEquals(62,value(volume,"floor"));assertEquals(65.125,value(volume,"top"));
 }
}
