package com.taremon.anchorlib.environment;
import com.taremon.anchorlib.action.TraitRequirement;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ScalarContractsTest {
 @Test void boundsPreserveAvailableZeroAndPrecision(){assertEquals(0,ScalarValue.available(-7).value());assertEquals(1,ScalarValue.available(9).value());assertEquals(.123456789,ScalarValue.available(.123456789).value());assertTrue(ScalarValue.available(0).available());}
 @Test void unavailableIsExplicitAndDistinctFromZero(){assertFalse(ScalarValue.UNAVAILABLE.available());assertTrue(Double.isNaN(ScalarValue.UNAVAILABLE.value()));assertNotEquals(ScalarValue.available(0),ScalarValue.UNAVAILABLE);assertEquals(ScalarValue.Availability.UNAVAILABLE,ScalarValue.UNAVAILABLE.availability());}
 @Test void availableRejectsNonFiniteValues(){assertThrows(IllegalArgumentException.class,()->ScalarValue.available(Double.NaN));assertThrows(IllegalArgumentException.class,()->ScalarValue.available(Double.POSITIVE_INFINITY));}
 @Test void falloffIsMonotonicFiniteAndBounded(){assertEquals(1,ScalarInfluence.contribution(1,0,2));assertEquals(.5,ScalarInfluence.contribution(1,1,2));assertEquals(0,ScalarInfluence.contribution(1,2,2));assertEquals(0,ScalarInfluence.contribution(1,100,2));assertEquals(.25,ScalarInfluence.contribution(.5,1,2));assertThrows(IllegalArgumentException.class,()->ScalarInfluence.contribution(1,-1,2));}
 @Test void allProfilesRequireEveryTrait(){var requirement=TraitRequirement.all(1|2|4);assertFalse(requirement.matches(1|2));assertTrue(requirement.matches(1|2|4));assertTrue(requirement.matches(1|2|4|8));}
 @Test void anyProfilesKeepConjunctionsAndDefensivelyCopy(){long[] alternatives={1|2,4|8|16};var requirement=TraitRequirement.any(alternatives);alternatives[0]=0;assertFalse(requirement.matches(1|4|8));assertTrue(requirement.matches(1|2));assertTrue(requirement.matches(4|8|16));assertThrows(IllegalArgumentException.class,()->TraitRequirement.any());}
}
