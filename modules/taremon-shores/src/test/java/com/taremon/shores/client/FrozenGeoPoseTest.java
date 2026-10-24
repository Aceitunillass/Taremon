package com.taremon.shores.client;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class FrozenGeoPoseTest {
 @Test void alternatingSharedRigModulesKeepTheirOwnFinalPoseWhilePaused(){
  var b=new GeoBone(null,"tentacle_0",false,0.,false,false);var bones=List.of(b);var first=new FrozenGeoPose();var second=new FrozenGeoPose();
  b.updateRotation(.1f,.2f,.3f);b.updatePosition(1,2,3);b.updateScale(1,1,1);first.capture(bones);
  b.updateRotation(-.3f,-.2f,-.1f);b.updatePosition(4,5,6);second.capture(bones);
  for(int frame=0;frame<1000;frame++){
   b.updateRotation(frame,frame,frame);b.updatePosition(frame,frame,frame);
   assertTrue(first.restore(bones));assertEquals(.1f,b.getRotX());assertEquals(2,b.getPosY());
   b.updateRotation(frame*.1f,0,0);assertTrue(second.restore(bones));assertEquals(-.3f,b.getRotX());assertEquals(5,b.getPosY());
  }
 }
}
