package com.taremon.shores.biology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class GrazerDietTest {
 BiologyStore store(){var s=new BiologyStore(UUID.randomUUID());var c=s.cell(0);c.known=c.aquatic=true;c.phyto=100;c.detritus=100;c.zoo=100;c.abiotic=100;var alga=s.spawn(0,SessileOrganism.Kind.MACROALGAE);alga.biomass=100;return s;}
 @Test void juvenileDietsDoNotShareTheGastropodDetritusRestriction(){assertNull(LocalFeeding.plan(ShoreMorph.MUREX,true,LocalFeeding.Food.ZOOPLANKTON));assertNotNull(LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,true,LocalFeeding.Food.MACROALGAE));assertNotNull(LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,true,LocalFeeding.Food.PHYTOPLANKTON));var s=store();var before=s.cell(0).zoo;var meal=LocalFeeding.eat(s,0,LocalFeeding.plan(ShoreMorph.CHONKY_SHRIMP,true,LocalFeeding.Food.ZOOPLANKTON),1);assertEquals(1,meal.mass());assertEquals(before-1,s.cell(0).zoo);for(var m:ShoreMorph.values())if(m.bivalve())assertNull(LocalFeeding.plan(m,true,LocalFeeding.Food.ZOOPLANKTON));}
 @Test void settledMolluskUsesAlgaeAndDetritusButNotPhyto(){var s=store();var macro=LocalFeeding.eat(s,0,LocalFeeding.plan(ShoreMorph.TURBAN_SNAIL,false,LocalFeeding.Food.MACROALGAE),1);var det=LocalFeeding.eat(s,0,LocalFeeding.plan(ShoreMorph.TURBAN_SNAIL,false,LocalFeeding.Food.DETRITUS),1);assertEquals(1,macro.mass());assertEquals(1,det.mass());assertTrue(macro.satiation()>det.satiation());assertNull(LocalFeeding.plan(ShoreMorph.TURBAN_SNAIL,false,LocalFeeding.Food.PHYTOPLANKTON));}
 @Test void hermitDetritusAndAlgaeReplaceLegacyPhytoDiet(){assertNull(LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,false,LocalFeeding.Food.PHYTOPLANKTON));assertEquals(.4,LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,false,LocalFeeding.Food.DETRITUS).preference());assertEquals(.3,LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,false,LocalFeeding.Food.MACROALGAE).preference());var choice=LocalFeeding.choose(store(),0,ShoreMorph.HERMIT_CRAB,false,1,1,GeneticProfile.of(Genome17.baseline()),"");assertEquals("DETRITUS",choice.chosen().candidate().target());}
 @Test void babiesUseDetritusWithoutAbioticCaloriesAndEmptyPoolsPayNothing(){var s=store();var before=s.cell(0).abiotic;var meal=LocalFeeding.eat(s,0,LocalFeeding.plan(ShoreMorph.MUREX,true,LocalFeeding.Food.DETRITUS),1);assertEquals(1,meal.mass());assertEquals(before,s.cell(0).abiotic);assertEquals(99,s.cell(0).detritus);s.cell(0).phyto=0;var empty=LocalFeeding.eat(s,0,LocalFeeding.plan(ShoreMorph.HERMIT_CRAB,false,LocalFeeding.Food.PHYTOPLANKTON),1);assertEquals(0,empty.mass());assertEquals(0,empty.satiation());assertEquals(0,empty.energyCost());}
}
