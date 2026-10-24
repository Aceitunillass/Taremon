package com.taremon.anchorlib.time;
import com.taremon.anchorlib.time.SimulationWorkGate;
import com.taremon.anchorlib.time.SimulationPlaybackClock;
import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.anchorlib.time.SimulationClock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;

class SimulationClockTest {
 private SimulationTime exposure(int rate,int worldTicks){SimulationClock clock=new SimulationClock();clock.rate(rate);SimulationTime subject=new SimulationTime();for(int t=0;t<worldTicks;t++){clock.advance(t,true);subject.advance(clock.deltaUnits());}return subject;}
 @Test void newAnchorClockDefaultsToOne(){SimulationClock c=new SimulationClock();assertEquals(2,c.rate());assertEquals(1d,c.speed());}
 @Test void legacyRunningMapsToOne(){assertEquals(2,SimulationClock.legacyRate(false,0,false));}
 @Test void legacyPausedMapsToZero(){assertEquals(0,SimulationClock.legacyRate(false,0,true));}
 @Test void newRateHasAuthorityOverObsoletePause(){assertEquals(6,SimulationClock.legacyRate(true,6,true));}
 @Test void pauseFreezesClockAndExposure(){assertEquals(0L,exposure(0,1000).now());}
 @Test void halfSpeedHasNoDrift(){assertEquals(500L,exposure(1,1001).now());assertEquals(1001L,exposure(1,1001).units());}
 @Test void oneSpeedPreservesTicks(){assertEquals(1000L,exposure(2,1000).now());}
 @Test void doubleSpeedDoublesTicks(){assertEquals(2000L,exposure(4,1000).now());}
 @Test void tripleSpeedTriplesTicks(){assertEquals(3000L,exposure(6,1000).now());}
 @Test void rateRoundTrip(){for(int rate:SimulationClock.RATES){SimulationClock restored=new SimulationClock();restored.restore(rate,79);assertEquals(rate,restored.rate());assertEquals(79L,restored.units());}}
 @Test void exposureReloadPreservesHalfTick(){SimulationTime a=exposure(1,5);SimulationTime b=new SimulationTime();b.restore(a.units());assertEquals(1,b.advance(1));assertEquals(3L,b.now());}
 @Test void ecologicalAgeIntegratesDelta(){long age=700;SimulationTime t=new SimulationTime();for(int i=0;i<100;i++)age+=t.advance(6);assertEquals(1000L,age);}
 @Test void cooldownAtEveryRateUsesLogicalTime(){for(int rate:new int[]{1,2,4,6}){SimulationTime t=new SimulationTime();long deadline=t.after(120);int world=0;while(!t.due(deadline)){t.advance(rate);world++;}assertEquals(240/rate,world);assertEquals(0L,t.remaining(deadline));}}
 @Test void driveCoalescingMatchesRepeatedBaseline(){double repeated=0;for(int i=0;i<3;i++)repeated=SimulationClock.approach(repeated,1,.35,.16,1);assertEquals(repeated,SimulationClock.approach(0,1,.35,.16,3),1e-12);}
 @Test void pauseResumeDoesNotAccumulateWorldGap(){SimulationClock c=new SimulationClock();c.advance(1,true);c.rate(0);for(int i=2;i<1002;i++)c.advance(i,true);assertEquals(1L,c.now());c.rate(6);c.advance(1002,true);assertEquals(4L,c.now());}
 @Test void halfSpeedResumePreservesFractionWithoutCatchUp(){SimulationClock c=new SimulationClock();SimulationTime subject=new SimulationTime();c.rate(0);for(int world=1;world<=40;world++){c.advance(world,true);subject.advance(c.deltaUnits());}assertEquals(0,subject.now());c.rate(1);for(int world=41;world<=80;world++){c.advance(world,true);subject.advance(c.deltaUnits());}assertEquals(20,subject.now());assertEquals(40,subject.units());}
 @Test void decisionsCoalesceWithoutReplay(){SimulationWorkGate gate=new SimulationWorkGate();long next=0;int passes=0;for(int world=0;world<100;world++){long sim=world*3L;if(sim>=next&&gate.allow(world,10)){passes++;next=SimulationClock.coalesce(next,sim,20);}assertFalse(gate.allow(world,10));}assertTrue(passes<=10);}
 @Test void pathfindingBudgetCannotFollowTripleTime(){SimulationWorkGate gate=new SimulationWorkGate();int paths=0;for(int world=0;world<100;world++){if(gate.allow(world,10))paths++;assertFalse(gate.allow(world,10));}assertEquals(10,paths);}
 @Test void stableStaggeringCoversAllPhases(){boolean[] phases=new boolean[20];for(int i=0;i<100;i++){UUID id=new UUID(0,i);phases[SimulationClock.phase(id,20)]=true;}for(boolean present:phases)assertTrue(present);}
 @Test void unassignedFallbackOneSpeedIsSafe(){SimulationTime t=new SimulationTime();long deadline=t.after(100);t.advance(2);assertEquals(1L,t.now());assertEquals(99L,t.remaining(deadline));t.advance(6);assertEquals(4L,t.now());assertEquals(96L,t.remaining(deadline));}
 @Test void unloadingDoesNotCatchUp(){SimulationClock c=new SimulationClock();c.advance(1,true);c.advance(100001,false);assertEquals(1L,c.now());assertEquals(0,c.deltaUnits());c.advance(100002,true);assertEquals(2L,c.now());}
 @Test void sameWorldTickAdvancesAnchorOnce(){SimulationClock c=new SimulationClock();c.rate(6);c.advance(10,true);c.advance(10,true);assertEquals(3L,c.now());}
 @Test void fractionalBoundaryMustNotLoseCooldown(){SimulationTime t=new SimulationTime();for(int i=0;i<39;i++)t.advance(1);assertFalse(t.due(20));t.advance(1);assertTrue(t.due(20));}
 @Test void crossedIntervalsCannotBeSkippedAtTripleSpeed(){assertEquals(1L,SimulationClock.intervals(19,22,20));assertEquals(1L,SimulationClock.intervals(99,102,100));assertEquals(0L,SimulationClock.intervals(20,20,20));}
 @Test void coalescedDeadlineAlwaysPointsBeyondNow(){assertEquals(80L,SimulationClock.coalesce(20,79,20));assertEquals(100L,SimulationClock.coalesce(20,80,20));}
 @Test void playbackRateChangesPreservePosition(){SimulationPlaybackClock p=new SimulationPlaybackClock();assertEquals(10d,p.sample(10,1));assertEquals(11d,p.sample(11,1));assertEquals(14d,p.sample(12,3));assertEquals(14d,p.sample(100,0));assertEquals(14.5,p.sample(101,.5));assertEquals(14.5,p.sample(101,3));}
 @Test void playbackIgnoresReorderedPartialFrames(){SimulationPlaybackClock p=new SimulationPlaybackClock();p.sample(0,1);p.sample(1,1);assertEquals(1d,p.sample(.9,3));assertEquals(4d,p.sample(2,3));}
 @Test void pausedMaintenancePhaseStillExistsAtHalfSpeed(){SimulationTime t=new SimulationTime();long last=0;int scans=0;for(int world=1;world<=200;world++){t.advance(1);if(SimulationWorkGate.maintenance(world,new UUID(0,0),20)){assertTrue(t.now()>last);last=t.now();scans++;}}assertEquals(10,scans);assertEquals(100L,last);}
 @Test void corruptRateFallsBackSafely(){assertEquals(2,SimulationClock.validRate(3));assertEquals(2,SimulationClock.validRate(-1));}
}
