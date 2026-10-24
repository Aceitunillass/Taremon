package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellGeometryResourceRegressionTest {
 @Test void shellLessBabiesDoNotRequestBabyUnderscoreResource(){
  for(var m:ShoreMorph.values())if(m.shell.isBlank()){
   assertEquals(.3+1.0/16,BurrowPose.bodyDepth(m.shell,true,.3),0,m.name());
   assertEquals(BurrowPose.depth(m.shell,.3),BurrowPose.bodyDepth(m.shell,true,.3),0);
  }
 }
 @Test void missingGeometryIsCachedAndBurialUsesBodyFallbackWithoutThrowing(){
  var first=ShellGeometry.voxels("regression_missing_shell");assertTrue(first.isEmpty());assertSame(first,ShellGeometry.voxels("regression_missing_shell"));
  assertEquals(.3+1.0/16,BurrowPose.depth("regression_missing_shell",.3),0);
  assertTrue(ShellGeometry.voxels("baby_").isEmpty());assertTrue(ShellGeometry.voxels(null).isEmpty());assertTrue(ShellGeometry.bore("regression_missing_shell",0).isEmpty());
 }
 @Test void everyMorphShellAndBabyResourceExistsAndValidBurialDepthIsUnchanged(){
  for(var m:ShoreMorph.values())if(!m.shell.isBlank())for(boolean baby:new boolean[]{false,true}){
   String kind=(baby?"baby_":"")+m.shell;assertNotNull(getClass().getResource("/assets/taremon_shores/shell_growth/"+kind+".json"),kind);
   var voxels=ShellGeometry.voxels(kind);assertFalse(voxels.isEmpty(),kind);
   for(double h:new double[]{.1,.3,3}){
    double original=voxels.stream().filter(v->!v.pearl()).mapToDouble(v->v.y()+1.0/16).max().orElse(0)+Math.max(2.0/16,h*.05);
    assertEquals(original,BurrowPose.bodyDepth(m.shell,baby,h),0,kind);
   }
  }
 }

 @Test void malformedAndNonFiniteGeometryIsRejectedAsAWholeWithoutPoisoningValidGeometry(){
  for(String kind:java.util.List.of("qa_missing_coordinates","qa_nonfinite_coordinates","qa_truncated_geometry")){
   var result=ShellGeometry.voxels(kind);assertTrue(result.isEmpty(),kind);
   assertSame(result,ShellGeometry.voxels(kind));assertEquals(.3+1.0/16,BurrowPose.depth(kind,.3),0);
  }
  assertFalse(ShellGeometry.voxels("clam_shell").isEmpty());
 }
}
