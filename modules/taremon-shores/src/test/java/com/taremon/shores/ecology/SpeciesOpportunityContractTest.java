package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;import org.junit.jupiter.params.ParameterizedTest;import org.junit.jupiter.params.provider.EnumSource;import static org.junit.jupiter.api.Assertions.*;
class SpeciesOpportunityContractTest {
 @ParameterizedTest @EnumSource(ShoreMorph.class) void everyBabyAndAdultRespectsHuntingAndAttachment(ShoreMorph morph){for(boolean baby:new boolean[]{false,true}){assertEquals(!baby&&(morph==ShoreMorph.MUREX||morph.predatoryShrimp()),ShoreBehaviorGates.hunt(morph,baby));assertFalse(ShoreBehaviorGates.mobile(morph,baby,false,true,false));assertFalse(ShoreBehaviorGates.mobile(morph,baby,false,false,true));assertEquals(!baby,ShoreBehaviorGates.reproduce(baby));}}
 @Test void intactAndPartialShellsHaveDistinctHandling(){var exposed=ShorePreyValue.murex(.35,0,false,0);var intact=ShorePreyValue.murex(.35,1,false,0);assertTrue(intact.handling()>exposed.handling());assertTrue(exposed.benefit()>intact.benefit());assertTrue(ShorePreyValue.murex(.35,1,true,0).benefit()>intact.benefit());}
}
