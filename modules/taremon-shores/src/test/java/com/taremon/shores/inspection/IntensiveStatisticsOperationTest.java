package com.taremon.shores.inspection;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import net.minecraft.core.BlockPos;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IntensiveStatisticsOperationTest {
 static EcosystemData.Anchor anchor()throws Exception{
  var a=new EcosystemData.Anchor(new UUID(4,5),BlockPos.ZERO,AnchorGeometry.CUBE_75);
  var env=new MarineEnvironment(a.grid("test"),new CellSampler(){public boolean loaded(long k){return true;}public CellSources scan(long k){return new CellSources(.3,0,0,1,false);}public long worldTick(){return 0;}public boolean raining(){return false;}public double surface(long k){return 20;}});
  var field=EcosystemData.Anchor.class.getDeclaredField("environment");field.setAccessible(true);field.set(a,env);return a;
 }
 @Test void reuseIsLexicalAndArraysKeepIndependentOwnership()throws Exception{
  var a=anchor();int[] calls={0};java.util.function.Supplier<double[]> source=()->new double[]{++calls[0],.2,.8,17};
  try(var op=new IntensiveStatisticsOperation(null,a)){var first=IntensiveStatisticsOperation.sample(null,a,"Temperature",source);first[0]=99;assertArrayEquals(new double[]{1,.2,.8,17},IntensiveStatisticsOperation.sample(null,a,"Temperature",source));assertEquals(1,calls[0]);}
  assertEquals(2,IntensiveStatisticsOperation.sample(null,a,"Temperature",source)[0]);
  try(var op=new IntensiveStatisticsOperation(null,a)){assertEquals(3,IntensiveStatisticsOperation.sample(null,a,"Temperature",source)[0]);}
 }
 @Test void waterProfileReadinessAndInvalidationPreventStaleDepthAndLight()throws Exception{
  var a=anchor();int[] calls={0};long key=a.geometry.keyAtIndex(0);java.util.function.Supplier<double[]> source=()->new double[]{++calls[0]};
  try(var op=new IntensiveStatisticsOperation(null,a)){
   assertEquals(1,IntensiveStatisticsOperation.sample(null,a,"Depth",source)[0]);a.environment(null).depth(key,false);
   assertEquals(2,IntensiveStatisticsOperation.sample(null,a,"Depth",source)[0]);assertEquals(2,IntensiveStatisticsOperation.sample(null,a,"Depth",source)[0]);
   a.environment(null).invalidate(key);assertEquals(3,IntensiveStatisticsOperation.sample(null,a,"Depth",source)[0]);
   assertEquals(4,IntensiveStatisticsOperation.sample(null,a,"Light",()->{a.environment(null).depth(key,false);return new double[]{++calls[0]};})[0]);
   assertEquals(5,IntensiveStatisticsOperation.sample(null,a,"Light",source)[0]);assertEquals(5,IntensiveStatisticsOperation.sample(null,a,"Light",source)[0]);
  }
 }
 @Test void nestedAnchorsRestoreOuterScopeAndUnavailableResultsRemainUnavailable()throws Exception{
  var a=anchor();var b=anchor();int[] calls={0};java.util.function.Supplier<double[]> source=()->{calls[0]++;return null;};
  try(var outer=new IntensiveStatisticsOperation(null,a)){assertNull(IntensiveStatisticsOperation.sample(null,a,"Salinity",source));try(var inner=new IntensiveStatisticsOperation(null,b)){assertNull(IntensiveStatisticsOperation.sample(null,b,"Salinity",source));}assertNull(IntensiveStatisticsOperation.sample(null,a,"Salinity",source));assertEquals(2,calls[0]);}
 }
}
