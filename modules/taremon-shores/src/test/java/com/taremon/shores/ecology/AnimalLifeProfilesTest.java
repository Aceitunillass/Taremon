package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import static org.junit.jupiter.api.Assertions.*;
class AnimalLifeProfilesTest {
 @Test void morphologyControlsMaturationButPaidNutritionRemainsRequired(){
  var g=GeneticProfile.of(Genome17.baseline());var shrimp=new AnimalLifeHistory(false,0);var urchin=new AnimalLifeHistory(true,0);shrimp.newborn();urchin.newborn();shrimp.ingest(8);urchin.ingest(8);
  assertTrue(shrimp.advance(16000,16000,0,1,1,0,g,AnimalLifeProfiles.of(ShoreMorph.CHONKY_SHRIMP).maturation()));
  assertFalse(urchin.advance(16000,16000,0,1,1,0,g,AnimalLifeProfiles.of(ShoreMorph.URCHIN).maturation()));
  assertEquals(1./3,urchin.development(),1e-9);
 }
 @Test void lifetimeIsFiniteMorphSpecificAndGeneticallyBounded(){
  var shortLife=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.LONGEVITY,1));var longLife=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.LONGEVITY,9));
  for(var m:ShoreMorph.values()){var p=AnimalLifeProfiles.of(m);assertTrue(p.lifespan(shortLife)<p.lifespan(longLife));assertTrue(p.lifespan(longLife)<p.lifespan()*1.21);}
  assertTrue(AnimalLifeProfiles.GULL.lifespan(longLife)>AnimalLifeProfiles.of(ShoreMorph.CHONKY_SHRIMP).lifespan(longLife));
 }
 @Test void hugeTimeStepCannotMatureWithoutEnoughFood(){var life=new AnimalLifeHistory(false,0);life.newborn();life.ingest(.1);assertFalse(life.advance(100000000,100000000,0,1,1,0,GeneticProfile.of(Genome17.baseline()),16000));assertEquals(.025,life.development(),1e-9);}
}
