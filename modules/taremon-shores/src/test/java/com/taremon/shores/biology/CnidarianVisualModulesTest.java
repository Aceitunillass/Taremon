package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.util.*;
class CnidarianVisualModulesTest {
 @Test void visualInstancesDoNotAliasBetweenEntitiesOrAdultBabyShellRigs(){var ids=new HashSet<Long>();for(int entity=1;entity<5;entity++)for(int slot=0;slot<68;slot++)assertTrue(ids.add(CnidarianVisualModules.instanceId(entity,slot)));}
 @Test void fractionalAnimationTimeStaysContinuousAtEverySimulationRate(){for(double rate:new double[]{.5,1,2,3}){double previous=-1;for(int tick=0;tick<4;tick++)for(int frame=0;frame<60;frame++){double now=tick*rate+CnidarianVisualModules.animationPartial(frame/60f,rate,false);assertTrue(now>=previous);assertEquals(rate/60,previous<0?rate/60:now-previous,1e-6);previous=now;}}}
 @Test void pauseRemovesFractionalMotion(){assertEquals(0,CnidarianVisualModules.animationPartial(.9f,3,true));}
 @Test void networkPositionsInterpolateWithoutTeleportingOrOvershoot(){double x=0;for(int remaining=3;remaining>0;remaining--){double next=CnidarianVisualModules.interpolate(x,3,remaining);assertEquals(1,next-x,1e-12);assertTrue(next<=3);x=next;}assertEquals(3,x);assertEquals(3,CnidarianVisualModules.interpolate(3,3,3));}
}
