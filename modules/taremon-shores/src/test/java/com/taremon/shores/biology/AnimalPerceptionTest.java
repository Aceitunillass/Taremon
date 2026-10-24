package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;import net.minecraft.world.phys.Vec3;import static org.junit.jupiter.api.Assertions.*;
class AnimalPerceptionTest {
 @Test void eyesExcludeRearAndDistantTargets(){assertTrue(AnimalPerception.inCone(new Vec3(0,0,1),new Vec3(0,0,5),8));assertFalse(AnimalPerception.inCone(new Vec3(0,0,1),new Vec3(0,0,-5),8));assertFalse(AnimalPerception.inCone(new Vec3(0,0,1),new Vec3(0,0,9),8));}
 @Test void peripheralVisionRetainsNearbySideAndBelow(){assertTrue(AnimalPerception.inCone(new Vec3(0,0,1),new Vec3(5,0,0),8));assertTrue(AnimalPerception.inCone(new Vec3(0,0,1),new Vec3(0,-5,0),8));}
 @Test void memoryCannotRevealAnUnvisitedCellAndExpires(){var m=new HabitatMemory();assertNull(m.recall(10,100));m.observe(10,.8,.5,100);assertEquals(.8,m.recall(10,200).score());assertNull(m.recall(10,2501));}
 @Test void memoryHasFiniteObservationBudget(){var m=new HabitatMemory();for(int i=0;i<100;i++)m.observe(i,.8,.5,100);assertNull(m.recall(0,200));assertNotNull(m.recall(99,200));}
}
