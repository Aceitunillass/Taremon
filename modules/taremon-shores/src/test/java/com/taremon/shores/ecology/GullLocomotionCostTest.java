package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GullLocomotionCostTest {
 @Test void flyingCostsTwoAndAHalfTimesWalkingAndMoreThanRest(){assertEquals(2.5,GullLocomotionCost.multiplier(true,true)/GullLocomotionCost.multiplier(false,true));assertTrue(GullLocomotionCost.multiplier(false,false)<GullLocomotionCost.multiplier(false,true));}
}
