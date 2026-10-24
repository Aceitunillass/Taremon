package com.taremon.shores.client;
import com.taremon.anchorlib.environmentmodule.client.*;
import com.taremon.anchorlib.environmentmodule.client.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CloudMotionTest {
 @Test void rainyAndOvercastDaysCoverSky(){assertEquals(1,CloudMotion.coverage(.2,.15));assertEquals(1,CloudMotion.canopy(.99));assertEquals(0,CloudMotion.canopy(.6));assertEquals(.4,CloudMotion.coverage(.4,0));}
 @Test void orbitStaysBoundedAndPauseHoldsIt(){for(int t=0;t<20000;t+=13){var p=CloudMotion.position(0,12,16,.004,.1,t);assertEquals(20,Math.hypot(p.x(),p.z()),1e-8);assertEquals(p,CloudMotion.position(0,12,16,.004,.1,t));}}
 @Test void fractionalFramesMoveContinuously(){var a=CloudMotion.position(1,0,3,.016,.5,100);var b=CloudMotion.position(1,0,3,.016,.5,100.5);assertEquals(.008,b.x()-a.x(),1e-8);assertEquals(b,CloudMotion.position(1,0,3,.016,.5,100.5));}
 @Test void frontDisappearsAtBoundaryAndCrossesSlowly(){assertEquals(0,CloudMotion.position(1,0,3,.004,0,0).fade());var a=CloudMotion.position(1,0,3,.004,.5,0);var b=CloudMotion.position(1,0,3,.004,.5,1);assertEquals(.004,b.x()-a.x(),1e-8);assertEquals(1,a.fade());}
}
