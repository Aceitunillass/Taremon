package com.taremon.shores.client;
import com.taremon.shores.biology.QuietTentaclePose;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class QuietTentaclePoseTest {
 @Test void quietHeldPoseStillMovesEachTentacle(){assertTrue(QuietTentaclePose.active("REST"));assertTrue(QuietTentaclePose.active("RETRACT"));assertFalse(QuietTentaclePose.active("BROADCAST_SPAWN"));var a=QuietTentaclePose.sample(0,100,true);assertNotEquals(a,QuietTentaclePose.sample(0,101,true));assertNotEquals(a,QuietTentaclePose.sample(1,100,true));assertEquals(a,QuietTentaclePose.sample(0,100,true));}
 @Test void fractionalClockIsContinuous(){var a=QuietTentaclePose.sample(2,10,false);var b=QuietTentaclePose.sample(2,10.01,false);assertNotEquals(a,b);assertTrue(Math.abs(a.x()-b.x())<.001);}
}
