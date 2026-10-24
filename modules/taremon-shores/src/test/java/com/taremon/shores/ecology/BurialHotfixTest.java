package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BurialHotfixTest {
 @Test void everyBuriedStateIsHiddenImmediatelyAndDuringEmergence(){for(String state:new String[]{"BURROWING","BURIED","BURIED_FILTERING","BURIED_REST"})assertTrue(ShoreActionPolicy.hiddenPrey(0,state));assertTrue(ShoreActionPolicy.hiddenPrey(.01f,"EMERGING"));assertFalse(ShoreActionPolicy.hiddenPrey(0,"FILTERING"));}
 @Test void buriedCirriAreVerticalAndNormalAnimationIsPreserved(){assertEquals(0,BurrowPose.cirriRotation("BURIED_FILTERING",-(float)Math.PI/2));assertEquals(-(float)Math.PI/2,BurrowPose.cirriRotation("FILTERING",-(float)Math.PI/2));assertEquals(.3f,BurrowPose.cirriRotation("COURTSHIP",.3f));}
 @Test void pivotStaysOnSurfaceThroughoutParentBreathingAndBurial(){for(double depth:new double[]{0,.1,.59375})for(double parent:new double[]{1,1.1,1.2}){double y=BurrowPose.surfaceCirriY(depth,1.5,parent,2.5/24.);double world=-depth+1.5*(2.5/24.+(.5+parent*(1+y))/16);assertEquals(0,world,1e-10);}}
 @Test void babyVeilIsRaisedWithoutMovingBody(){for(double depth:new double[]{0,.2,.4})assertEquals(.125,-depth+(1+BurrowPose.babySurfaceCirriY(depth))/16,1e-10);}
 @Test void exportCirriSurfaceOffsets()throws Exception{var out=new com.google.gson.JsonArray();for(int i=0;i<20;i++){double time=i/20.*1.2,parent=time<=.6?1+time/.6*.2:1.2-(time-.6)/.6*.2;var row=new com.google.gson.JsonObject();row.addProperty("parent",parent);row.addProperty("y",BurrowPose.surfaceCirriY(.59375,1.5,parent,2.5/24.));row.addProperty("rotation",BurrowPose.cirriRotation("BURIED_FILTERING",-(float)Math.PI/2));out.add(row);}var path=java.nio.file.Path.of("build/validation/cirri-surface-pose.json");java.nio.file.Files.createDirectories(path.getParent());java.nio.file.Files.writeString(path,new com.google.gson.Gson().toJson(out));}
}
