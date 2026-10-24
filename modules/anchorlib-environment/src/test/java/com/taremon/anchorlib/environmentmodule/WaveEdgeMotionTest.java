package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.sky.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaveEdgeMotionTest {
 @Test void blockedAndRecedingEdgesDoNotSpill(){assertEquals(0,WaveEdgeMotion.spill(1.4,1,.5,0).reach());assertEquals(0,WaveEdgeMotion.spill(.9,1,.5,3).reach());}
 @Test void positiveCrestAdvancesAndFallsWithinClearance(){var p=WaveEdgeMotion.spill(1.5,1,.5,2);assertEquals(.7,p.reach(),1e-8);assertEquals(2,p.drop());assertEquals(1.5,WaveEdgeMotion.height(1.5,1,p.drop(),0));assertEquals(-1,WaveEdgeMotion.height(1.5,1,p.drop(),1));assertTrue(WaveEdgeMotion.spill(1.1,1,.5,2).reach()<p.reach());}
 @Test void waveMovesSmoothlyWithFractionalTimeAndPause(){double a=WaveModel.height(4,12,3,150,.8),b=WaveModel.height(4,12,3,150.01,.8);assertNotEquals(a,b);assertTrue(Math.abs(a-b)<.001);assertEquals(a,WaveModel.height(4,12,3,150,.8));}
}
