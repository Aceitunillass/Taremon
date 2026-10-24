package com.taremon.anchorlib.stats;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class NormalizedAuditTest {
 @Test void invalidDenominatorsCannotEscapeIntoScores(){for(double max:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,0,-1})assertEquals(0,Normalized.score(1,max));assertEquals(.5,Normalized.score(5,10));assertEquals(1,Normalized.score(20,10));}
}
