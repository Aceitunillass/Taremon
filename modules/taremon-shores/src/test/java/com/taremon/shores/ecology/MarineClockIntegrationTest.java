package com.taremon.shores.ecology;
import com.taremon.anchorlib.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MarineClockIntegrationTest {
 private SimulationTime exposure(int rate,int worldTicks){SimulationClock clock=new SimulationClock();clock.rate(rate);SimulationTime subject=new SimulationTime();for(int t=0;t<worldTicks;t++){clock.advance(t,true);subject.advance(clock.deltaUnits());}return subject;}
 @Test void spongeFeedingDependsOnExposure(){assertEquals(SpongeMetabolism.remaining(100,200),SpongeMetabolism.remaining(100,(int)exposure(4,100).now()));assertEquals(100,SpongeMetabolism.remaining(100,(int)exposure(0,100).now()));}
 @Test void filteringGrowthIntegratesLogicalTime(){assertEquals(120d,GrowthProgress.credit(0,(int)exposure(6,40).now(),1));assertEquals(0d,GrowthProgress.credit(0,(int)exposure(0,40).now(),1));}
}
