package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GrowthProgressTest {
 @Test void interruptedFilteringStillBuildsShell(){double credit=0;for(int i=0;i<4;i++)credit=GrowthProgress.credit(credit,20,1);assertTrue(GrowthProgress.ready(credit,80));}
 @Test void partiallyPaidWindowsBuildProportionally(){double credit=GrowthProgress.credit(0,100,.4);assertFalse(GrowthProgress.ready(credit,80));credit=GrowthProgress.credit(credit,100,.4);assertTrue(GrowthProgress.ready(credit,80));}
 @Test void unpaidOrPausedTimeDoesNotAdvance(){assertEquals(10,GrowthProgress.credit(10,100,0));assertEquals(10,GrowthProgress.credit(10,0,1));}
}
