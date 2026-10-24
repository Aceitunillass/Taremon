package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.shores.ecology.PursuitRules.*;
class PursuitRulesTest {
 @Test void finishedOneNodePathCannotBeAcceptedAsChasingPrey(){assertFalse(usableRoute(true,1));assertFalse(usableRoute(false,8));assertTrue(usableRoute(true,2));}
 @Test void completedPathCanStillUseCollisionCheckedFinalSteering(){assertFalse(canSteer(true,false));assertTrue(canSteer(true,true));assertTrue(canSteer(false,false));}
 @Test void directApproachNeverCrossesSolidObstacles(){assertFalse(finalApproach(4,false));assertTrue(finalApproach(4,true));}
 @Test void nearPreyIsAttackedInsteadOfMovingIntoIt(){assertFalse(finalApproach(STRIKE_DISTANCE_SQUARED,true));assertTrue(finalApproach(STRIKE_DISTANCE_SQUARED+.001,true));}
 @Test void farPreyStillRequiresAPath(){assertTrue(finalApproach(9,true));assertFalse(finalApproach(9.001,true));}
}
