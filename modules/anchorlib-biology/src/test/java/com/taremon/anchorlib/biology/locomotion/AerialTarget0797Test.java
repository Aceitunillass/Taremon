package com.taremon.anchorlib.biology.locomotion;
import net.minecraft.world.phys.Vec3;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class AerialTarget0797Test {
 @Test void minorMovingTargetsDoNotEraseFailureHistory(){
  var c=new AerialController();var p=new AerialController.Profile(.2,.55,.045,.16,0,0,true,0,.1);
  var e=new AerialController.Environment(){public boolean clear(Vec3 p){return p.x<1;}public boolean inside(Vec3 p){return true;}public double supportHeight(Vec3 p){return Double.NaN;}};
  Vec3 pos=Vec3.ZERO;AerialController.Step step=null;
  for(int i=0;i<600;i++){c.target(new Vec3(10,0,i%2==0?.15:-.15));step=c.step(pos,1,p,e,false);pos=pos.add(step.motion());}
  assertTrue(step.blocked());
 }
}
