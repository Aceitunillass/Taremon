package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HabitatProfilesTest {
 final GeneticProfile genes=GeneticProfile.of(Genome17.baseline());
 HabitatProfiles.Inputs input(double oxygen,long traits,double food){return new HabitatProfiles.Inputs(true,.5,1,.4,.65,oxygen,traits,food,food,food,food,food);}
 @Test void fictionalUrchinAndHydrothermalRazorHaveDifferentRealPreferences(){var cold=new HabitatProfiles.Inputs(true,.12,1,.25,.7,1,-1L,100,100,100,100,100);var hot=new HabitatProfiles.Inputs(true,.9,1,.08,.9,1,-1L,100,100,100,100,100);assertTrue(HabitatProfiles.evaluate(ShoreMorph.URCHIN,HabitatProfiles.Context.BABY,cold,genes).score()>HabitatProfiles.evaluate(ShoreMorph.URCHIN,HabitatProfiles.Context.BABY,hot,genes).score());assertTrue(HabitatProfiles.evaluate(ShoreMorph.RAZOR_LIMPET,HabitatProfiles.Context.BABY,hot,genes).score()>HabitatProfiles.evaluate(ShoreMorph.RAZOR_LIMPET,HabitatProfiles.Context.BABY,cold,genes).score());}
 @Test void oxygenHardGateCannotBeCompensatedByEverythingElse(){var score=HabitatProfiles.evaluate(ShoreMorph.MUSSEL,HabitatProfiles.Context.HATCHING,input(.01,-1L,10000),genes);assertEquals(0,score.score());assertEquals("critical oxygen hard gate",score.hardGate());}
 @Test void unsuitableSettlementHasZeroWeight(){var drySubstrate=HabitatProfiles.evaluate(ShoreMorph.CLAM,HabitatProfiles.Context.SETTLEMENT,input(.8,SubstrateTraits.CONSOLIDATED.bit,100),genes);assertEquals(0,drySubstrate.score());assertEquals("substrate",drySubstrate.limiting());assertTrue(HabitatProfiles.evaluate(ShoreMorph.CLAM,HabitatProfiles.Context.SETTLEMENT,input(.8,SubstrateTraits.GRANULAR.bit,100),genes).score()>0);}
 @Test void larvalGastropodsRequireDetritusAndStructuralMinerals(){var i=new HabitatProfiles.Inputs(true,.5,1,.4,.65,.8,-1L,100,100,0,100,100);assertEquals(0,HabitatProfiles.evaluate(ShoreMorph.TURBAN_SNAIL,HabitatProfiles.Context.LARVAL,i,genes).score());}
 @Test void allMorphContextsStayBoundedAndReportLimitingFactor(){for(var m:ShoreMorph.values())for(var context:HabitatProfiles.Context.values()){var result=HabitatProfiles.evaluate(m,context,input(.8,-1L,100),genes);assertTrue(result.score()>=0&&result.score()<=1);assertFalse(result.limiting().isEmpty());}}
 @Test void hatchlingsUseJuvenileDietNotAdultFoodPool(){var i=new HabitatProfiles.Inputs(true,.5,1,.4,.65,.8,-1L,100,100,0,100,100);assertEquals(0,HabitatProfiles.evaluate(ShoreMorph.TURBAN_SNAIL,HabitatProfiles.Context.HATCHING,i,genes).score());var organic=new HabitatProfiles.Inputs(true,.55,1,.4,.65,.8,-1L,0,0,100,100,0);assertTrue(HabitatProfiles.evaluate(ShoreMorph.HERMIT_CRAB,HabitatProfiles.Context.BABY,organic,genes).score()>0);}

}
