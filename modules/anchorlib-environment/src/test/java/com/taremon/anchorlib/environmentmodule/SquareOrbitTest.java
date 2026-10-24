package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.sky.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SquareOrbitTest {
 @Test void squareIsPeriodicContinuousAndOnItsPerimeter(){for(int i=-400;i<800;i++){double phase=i/400.;var p=SquareOrbit.point(phase,1.2);var q=SquareOrbit.point(phase+1,1.2);assertEquals(1.2,Math.max(Math.abs(p.x()),Math.abs(p.z())),1e-10);assertEquals(p.x(),q.x(),1e-10);assertEquals(p.z(),q.z(),1e-10);}for(double corner:new double[]{0,.25,.5,.75,1}){var a=SquareOrbit.point(corner-1e-8,1.2);var b=SquareOrbit.point(corner+1e-8,1.2);assertTrue(Math.hypot(a.x()-b.x(),a.z()-b.z())<1e-6);}}
 @Test void hostTransfersAreContinuousAndDeterministic(){boolean moon=false,sun=false;for(int i=0;i<40;i++){double t=i*5600.;double a=SquareOrbit.moonWeight(42,0,t-1e-6),b=SquareOrbit.moonWeight(42,0,t+1e-6);assertEquals(a,b,1e-9);double settled=SquareOrbit.moonWeight(42,0,t+300);assertEquals(settled,SquareOrbit.moonWeight(42,0,t+300));moon|=settled==1;sun|=settled==0;}assertTrue(moon&&sun);}
 @Test void pauseFreezesOrbitalClock(){var v=new EnvironmentView(42,true,1,900,0,0,0,.5,0,0,0);assertEquals(v.clock(0),v.clock(10));assertEquals(v.moonAngle(0),v.moonAngle(10));}
}
