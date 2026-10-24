package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ExplorationRulesTest {
 @Test void knowledgeDoesNotGrantSightOfDistantTargets(){assertFalse(ExplorationRules.visible(900,true));assertFalse(ExplorationRules.visible(4,false));assertTrue(ExplorationRules.visible(64,true));}
 @Test void explorationUsesBoundedStepsForDistantZones(){assertEquals(8,ExplorationRules.step(40));assertEquals(-8,ExplorationRules.step(-40));assertEquals(3,ExplorationRules.step(3));}
 @Test void shelteredMusselsRetainMoistureForLonger(){assertTrue(ExplorationRules.moistureRate(true,true,true,3)<.1);assertEquals(.6,ExplorationRules.moistureRate(false,false,true,3),1e-9);}
}
