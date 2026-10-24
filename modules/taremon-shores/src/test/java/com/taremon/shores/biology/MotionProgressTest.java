package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import com.taremon.anchorlib.ai.MotionProgress;
import static org.junit.jupiter.api.Assertions.*;
class MotionProgressTest {
 @Test void stalledCommitmentExpiresAndCanRetry(){var p=new MotionProgress();assertFalse(p.sample(0,0,0,true));for(int i=0;i<3;i++)assertFalse(p.sample(0,0,0,true));assertTrue(p.sample(0,0,0,true));assertFalse(p.sample(0,0,0,true));}
 @Test void RealMotionAndIntentionalRestCannotTripTheRecovery(){var p=new MotionProgress();for(int i=0;i<30;i++)assertFalse(p.sample(i*.1,0,0,true));for(int i=0;i<30;i++)assertFalse(p.sample(3,0,0,false));p.reset();assertFalse(p.sample(0,0,0,true));}
}
