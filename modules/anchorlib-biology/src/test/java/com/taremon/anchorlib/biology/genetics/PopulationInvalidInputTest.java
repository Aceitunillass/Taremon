package com.taremon.anchorlib.biology.genetics;
import net.minecraft.nbt.CompoundTag;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class PopulationInvalidInputTest {
 @Test void invalidMixCannotDestroyTheExistingPopulation(){var first=new PopulationGenetics(1);var second=new PopulationGenetics(2);var before=first.cohorts();first.mix(second,Double.NaN);assertEquals(before,first.cohorts());assertEquals(1,first.cohorts().stream().mapToDouble(PopulationGenetics.Cohort::fraction).sum(),1e-10);}
 @Test void invalidSavedDivisionRemainderIsRepaired(){var tag=new CompoundTag();tag.putDouble("DivisionMass",Double.NaN);var p=new PopulationGenetics(1);p.load(tag);assertEquals(0,p.save().getDouble("DivisionMass"));}
}
