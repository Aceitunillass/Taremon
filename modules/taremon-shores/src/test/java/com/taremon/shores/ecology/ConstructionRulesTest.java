package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ConstructionRulesTest {
 @Test void interruptedPartiallyFedAnimalEventuallyCompletesMusselShell(){double credit=0;int energy=900,steps=0;boolean rest=false;for(int window=0;window<500&&steps<92;window++){rest=ConstructionRules.needsRest(energy,rest);energy=Math.min(1000,energy+(rest?20:5));credit=Math.min(180,GrowthProgress.credit(credit,40,.75));if(GrowthProgress.ready(credit,80)&&ConstructionRules.canBuild(0,energy)){steps++;credit-=80;energy-=18;}}assertEquals(92,steps);}
 @Test void tiredBuilderRecoversBeforeReturningToConstruction(){assertTrue(ConstructionRules.needsRest(299,false));assertTrue(ConstructionRules.needsRest(499,true));assertFalse(ConstructionRules.needsRest(500,true));assertFalse(ConstructionRules.canBuild(600,900));}
}
