package com.taremon.anchorlib.biology.locomotion;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AerialPursuitTest {
 private AerialController.Environment environment(double support){return new AerialController.Environment(){public boolean clear(Vec3 p){return true;}public boolean inside(Vec3 p){return true;}public double supportHeight(Vec3 p){return support;}};}
 @Test void movingTargetDoesNotRestartTakeoff(){var c=new AerialController();var profile=new AerialController.Profile(.28,.55,.045,.16,0,.15,true,0,.22);Vec3 bird=new Vec3(0,3,0),prey=new Vec3(6,.25,0);for(int i=0;i<100;i++){prey=prey.add(.04,0,0);c.target(prey);var step=c.step(bird,1,profile,environment(0),false);bird=bird.add(step.motion());assertTrue(bird.y<=3.01,"pursuit must descend, not repeatedly climb");}assertTrue(bird.distanceTo(prey)<.6,"intercept moving prey at its real height");}
 @Test void retargetPreservesCruiseStage(){var c=new AerialController();var profile=new AerialController.Profile(.2,.5,.04,.12,3,.15,true,5,.22);c.target(new Vec3(8,3,0));c.step(new Vec3(0,3,0),1,profile,environment(0),false);assertEquals(AerialController.Stage.CRUISE,c.stage());c.target(new Vec3(8.2,3,0));assertEquals(AerialController.Stage.CRUISE,c.stage());}
 @Test void missingSupportNeverAddsHeightToCurrentPosition(){var c=new AerialController();var profile=new AerialController.Profile(.2,.5,.04,.12,3,.15,true,5,.22);Vec3 bird=new Vec3(0,9,0);for(int i=0;i<100;i++){c.target(new Vec3(8+i*.02,3,0));var step=c.step(bird,1,profile,environment(Double.NaN),false);assertEquals(3,step.desiredAltitude(),.001);bird=bird.add(step.motion());assertTrue(bird.y<=9);}assertTrue(bird.y<4);}
}
