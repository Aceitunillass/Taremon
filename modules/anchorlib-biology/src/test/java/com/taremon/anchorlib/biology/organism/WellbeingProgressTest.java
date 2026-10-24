package com.taremon.anchorlib.biology.organism;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WellbeingProgressTest {
 @Test void initialSnapshotIsNotRewarded(){assertEquals(500,new WellbeingProgress().sample(0,1000,500,0,1));}
 @Test void recoveringNeedsGivesSmallPositiveCredit(){var w=new WellbeingProgress();w.sample(900,200,500,.8,.5);assertEquals(590,w.sample(500,600,500,.4,.5));}
 @Test void happinessBonusNeverFeedsItself(){var w=new WellbeingProgress();w.sample(500,500,500,0,.5);int p=w.sample(500,500,600,0,.5);assertEquals(601,p);for(int i=0;i<1000;i++)p=w.sample(500,500,p,0,.5);assertEquals(601,p);}
 @Test void deterioratingNeedsDoNotCreateRewards(){var w=new WellbeingProgress();w.sample(100,900,500,.1,.7);assertEquals(400,w.sample(900,100,400,.9,.2));}
 @Test void habitatOscillationCannotFarmHappiness(){var w=new WellbeingProgress();w.sample(500,500,500,0,.5);int p=w.sample(500,500,500,0,.7);assertEquals(520,p);for(int i=0;i<100;i++){p=w.sample(500,500,p,0,.2);p=w.sample(500,500,p,0,.7);}assertEquals(520,p);}
 @Test void fractionalRewardsEventuallyReachIntegerStats(){var w=new WellbeingProgress();int p=w.sample(500,100,500,0,.5);for(int e=101;e<=200;e++)p=w.sample(500,e,p,0,.5);assertEquals(501,p);}
 @Test void eventsHaveOnePercentBonusAndClamp(){var w=new WellbeingProgress();assertEquals(601,w.event(500,100));assertEquals(1000,w.event(990,30));}
 @Test void contactCreditIsBoundedBySimulationTime(){var w=new WellbeingProgress();assertEquals(503,w.contact(500,0,3));assertEquals(503,w.contact(503,20,3));assertEquals(506,w.contact(503,100,3));}
}
