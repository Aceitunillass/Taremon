package com.taremon.anchorlib.biology.genetics;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.genetics.Genome17.Locus.*;
class Genome17Test {
 static class Fixed extends Random {
  final double chance,normal;final boolean parent;
  Fixed(double chance,double normal,boolean parent){this.chance=chance;this.normal=normal;this.parent=parent;}
  @Override public double nextDouble(){return chance;}
  @Override public double nextGaussian(){return normal;}
  @Override public boolean nextBoolean(){return parent;}
  @Override public int nextInt(int bound){return 0;}
 }
 @Test void singleDiscreteSchemaAndDefensiveStorage(){assertEquals(17,Genome17.Locus.values().length);var v=Genome17.baseline().values();var g=new Genome17(v);v[3]=9;assertEquals(5,g.value(DRIVE_INTENSITY));assertThrows(IllegalArgumentException.class,()->g.with(DRIVE_INTENSITY,0));assertThrows(IllegalArgumentException.class,()->g.with(PHENOTYPIC_VARIANT,26));}
 @Test void ordinarySexualFloorMeanAndLinkedCoreDonor(){var a=Genome17.baseline().with(DRIVE_INTENSITY,2).with(PRIMARY_VALUE,2).with(DEPRIVATION_TOLERANCE,3).with(CRISIS_PRIORITY,4);var b=Genome17.baseline().with(DRIVE_INTENSITY,9);var c=Genome17.sexual(a,b,new Fixed(1,0,true));assertEquals(5,c.value(DRIVE_INTENSITY));for(var locus:List.of(PRIMARY_VALUE,DEPRIVATION_TOLERANCE,CRISIS_PRIORITY))assertEquals(a.value(locus),c.value(locus));}
 @Test void mutationUsesSpecifiedSigmaFloorAndClamp(){assertEquals(3.5,Genome17.sigma(2,9));assertEquals(1,Genome17.sigma(4,5));var a=Genome17.baseline().with(DRIVE_INTENSITY,2);var b=Genome17.baseline().with(DRIVE_INTENSITY,9);assertEquals(9,Genome17.sexual(a,b,new Fixed(0,2,true)).value(DRIVE_INTENSITY));assertEquals(1,Genome17.sexual(a,b,new Fixed(0,-2,true)).value(DRIVE_INTENSITY));assertEquals(5,Genome17.sexual(a,b,new Fixed(0,0,true)).value(DRIVE_INTENSITY));}
 @Test void asexualCopiesAndMutationDoesNotCopyOldCategory(){var g=Genome17.generate(new Random(4));assertEquals(g,Genome17.asexual(g,new Fixed(1,0,true)));var m=Genome17.asexual(g,new Fixed(0,0,true));for(var l:Genome17.Locus.values())if(l.numeric())assertEquals(g.value(l),m.value(l));else assertNotEquals(g.value(l),m.value(l));}
 @Test void nbtRoundtripIncludesLatentVariantAndDeterministicMigration(){var g=Genome17.generate(new Random(12)).with(PHENOTYPIC_VARIANT,25);assertEquals(g,Genome17.load(g.save()));assertEquals("Z",g.phenotype());assertEquals(Genome17.legacy(9),Genome17.legacy(9));assertEquals(17,g.inspect(Set.of()).getAsJsonArray("loci").size());}
 @Test void boundedProfilesNeutralBaselineMonotonicThresholdAndPersistence(){var g=Genome17.baseline();assertEquals(1,GeneticProfile.of(g).metabolism());assertTrue(GeneticProfile.of(g.with(ACTION_THRESHOLD,9)).startThreshold()>GeneticProfile.of(g.with(ACTION_THRESHOLD,1)).startThreshold());assertTrue(GeneticProfile.of(g.with(PERSISTENCE,9)).abortThreshold()<GeneticProfile.of(g.with(PERSISTENCE,1)).abortThreshold());}
}
