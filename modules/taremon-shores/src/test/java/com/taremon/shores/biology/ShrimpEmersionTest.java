package com.taremon.shores.biology;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.environment.MoistureTolerance;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShrimpEmersionTest {
 @Test void humidCoastalCellCannotKeepAnEmersedShrimpPermanentlyHydrated(){for(var m:ShoreMorph.values())if(m.shrimp()){var t=MoistureTolerance.of(m);assertEquals(0,t.exposure(m,true,0));assertTrue(t.exposure(m,false,1)>0);assertTrue(t.exposure(m,false,0)>t.exposure(m,false,1));}}
 @Test void DryLocomotionRemainsPossibleButCostsMore(){for(var m:ShoreMorph.values())if(m.shrimp()){assertTrue(EmersionLocomotion.speed(m,false)>0);assertTrue(EmersionLocomotion.speed(m,false)<EmersionLocomotion.speed(m,true));assertTrue(EmersionLocomotion.cost(m,false)>EmersionLocomotion.cost(m,true));}assertTrue(MoistureTolerance.of(ShoreMorph.PRAWN).dryRate()>MoistureTolerance.of(ShoreMorph.CRAYFISH).dryRate());}
}
