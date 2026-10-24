package com.taremon.anchorlib.biology.lifecycle;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AnimalLifeHistoryTest {
 @Test void babiesCannotReproduceRegardlessOfFertility(){var life=new AnimalLifeHistory(false,2);life.newborn();assertFalse(life.reproductive(0,1,1,0,true));assertEquals(2,AnimalLifeHistory.AgeStage.values().length);assertEquals(AnimalLifeHistory.Sex.FEMALE,life.sex());}
 @Test void maturationRequiresTimeAndPaidNutritionAndStressDelays(){var genes=GeneticProfile.of(Genome17.baseline());var fed=new AnimalLifeHistory(false,2);var starved=new AnimalLifeHistory(false,2);var stressed=new AnimalLifeHistory(false,2);for(var l:List.of(fed,starved,stressed))l.newborn();fed.ingest(8);stressed.ingest(8);assertFalse(starved.advance(24000,24000,0,1,1,0,genes));assertTrue(fed.advance(24000,24000,0,1,1,0,genes));assertFalse(stressed.advance(24000,24000,0,1,1,1,genes));assertTrue(stressed.development()<1);assertTrue(fed.reproductive(0,1,1,0,true));assertFalse(fed.reproductive(0,1,1,0,false));}
 @Test void babiesAndSexSurviveNbtAndLegacyAdultsRemainAdults(){var life=new AnimalLifeHistory(true,1);life.newborn();life.ingest(4);life.advance(2000,2000,0,1,1,0,GeneticProfile.of(Genome17.baseline()));var tag=new CompoundTag();life.save(tag);var copy=new AnimalLifeHistory(false,0);copy.load(tag);assertEquals(life.development(),copy.development());assertEquals(AnimalLifeHistory.Sex.HERMAPHRODITE,copy.sex());assertEquals(AnimalLifeHistory.AgeStage.BABY,copy.stage());copy.load(new CompoundTag());assertEquals(AnimalLifeHistory.AgeStage.ADULT,copy.stage());}
}
