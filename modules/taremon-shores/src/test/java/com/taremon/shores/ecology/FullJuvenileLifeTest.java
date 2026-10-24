package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FullJuvenileLifeTest {
 @Test void everyMorphCompletesItsOwnPaidDevelopmentFromBirthAcrossReload(){for(var morph:ShoreMorph.values())complete(AnimalLifeProfiles.of(morph).maturation());complete(AnimalLifeProfiles.GULL.maturation());}
 void complete(long baseline){var genes=GeneticProfile.of(Genome17.baseline());var life=new AnimalLifeHistory(false,4);life.newborn();long age=0;boolean matured=false,reloaded=false;for(int i=0;i<baseline/20*5;i++){age+=20;life.ingest(.01);matured=life.advance(20,age,.1,1,1,0,genes,baseline);assertFalse(life.reproductive(0,1,1,0,true)&&!matured);if(!reloaded&&life.development()>.4){var tag=new CompoundTag();life.save(tag);var restored=new AnimalLifeHistory(false,8);restored.load(tag);assertEquals(life.development(),restored.development());life=restored;reloaded=true;}if(matured)break;}assertTrue(reloaded);assertTrue(matured,"paid newborn life must progress to adulthood");assertEquals(AnimalLifeHistory.AgeStage.ADULT,life.stage());assertTrue(life.reproductive(0,1,1,0,true));}
 @Test void noFoodAndPauseNeverMatureDespiteAge(){var l=new AnimalLifeHistory(false,0);l.newborn();var genes=GeneticProfile.of(Genome17.baseline());for(int i=0;i<10000;i++)l.advance(20,i*20,0,1,1,0,genes,100);assertEquals(0,l.development());l.ingest(8);l.advance(0,999999,0,1,1,0,genes,100);assertEquals(0,l.development());}
}
