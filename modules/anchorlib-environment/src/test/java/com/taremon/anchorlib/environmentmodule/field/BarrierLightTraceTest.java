package com.taremon.anchorlib.environmentmodule.field;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
final class BarrierLightTraceTest {
 @Test void unbarrieredSamplesAreExactlyPreserved(){for(double value:new double[]{0,.17,.5,1})assertEquals(value,BarrierLightTrace.resolve(value,false,true,false),0);}
 @Test void exteriorCannotCrossBarrier(){assertEquals(0,BarrierLightTrace.resolve(1,true,false,false));assertEquals(0,BarrierLightTrace.resolve(1,false,true,true));}
 @Test void interiorSunSurvivesOpaqueLaboratoryCeiling(){assertEquals(1,BarrierLightTrace.resolve(0,true,true,false));}
}
