package com.taremon.anchorlib.biology.genetics;
import com.taremon.anchorlib.biology.genetics.PopulationGenetics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PopulationGeneticsTest {
 @Test void mixtureConservesVariantFrequenciesAndFractions(){var a=new PopulationGenetics(4);var b=new PopulationGenetics(8);var before=a.variants();var incoming=b.variants();a.mix(b,.3);var after=a.variants();for(int i=0;i<26;i++)assertEquals(.7*before[i]+.3*incoming[i],after[i],1e-12);assertEquals(1,a.cohorts().stream().mapToDouble(PopulationGenetics.Cohort::fraction).sum(),1e-12);}
 @Test void diversitySurvivesNbtAndDivisionBudget(){var a=new PopulationGenetics(4);for(int i=0;i<1000;i++)a.grow(4,100);assertTrue(a.cohorts().size()<=PopulationGenetics.MAX_COHORTS);var b=new PopulationGenetics(4);b.load(a.save());assertArrayEquals(a.variants(),b.variants(),1e-12);assertEquals(a.cohorts(),b.cohorts());}
 @Test void migrationOfEmptyLegacyTagIsStable(){var a=new PopulationGenetics(8);a.load(new net.minecraft.nbt.CompoundTag());assertEquals(new PopulationGenetics(8).cohorts(),a.cohorts());assertTrue(a.cohorts().size()>1);}
}
