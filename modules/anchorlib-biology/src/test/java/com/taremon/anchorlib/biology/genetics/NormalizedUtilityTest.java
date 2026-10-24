package com.taremon.anchorlib.biology.genetics;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class NormalizedUtilityTest {
 NormalizedUtility.Candidate c(double benefit,boolean gate){return new NormalizedUtility.Candidate("feed","food",Genome17.Primary.RESOURCE,benefit,1,0,0,0,0,0,gate,"unreachable");}
 @Test void gatesCannotBeOverriddenByUrgency(){var p=GeneticProfile.of(Genome17.baseline());var d=NormalizedUtility.choose(List.of(c(1,false)),p,"","");assertNull(d.chosen());assertEquals(0,d.evaluations().getFirst().score());assertEquals("unreachable",d.evaluations().getFirst().rejection());}
 @Test void persistenceUsesAbortThresholdRatherThanScoreBonus(){var p=GeneticProfile.of(Genome17.baseline());var candidate=c(.2,true);var start=NormalizedUtility.choose(List.of(candidate),p,"","");var continuing=NormalizedUtility.choose(List.of(candidate),p,"feed","food");assertNull(start.chosen());assertNotNull(continuing.chosen());assertEquals(start.evaluations().getFirst().score(),continuing.chosen().score());}
 @Test void everyScoreIsBoundedAndInputsAreImmutable(){var p=GeneticProfile.of(Genome17.baseline());for(int n=0;n<200;n++){var c=new NormalizedUtility.Candidate("move","x",Genome17.Primary.ENERGY,n-10,n,2,2,2,2,2,true,"");var e=NormalizedUtility.evaluate(c,p,false);assertTrue(e.score()>=0&&e.score()<=1);assertEquals(1,c.energyCost());}assertEquals(0,NormalizedUtility.unit(Double.NaN));}
 @Test void geneticPerceivedCostDoesNotChangeActualCost(){var c=new NormalizedUtility.Candidate("feed","x",Genome17.Primary.RESOURCE,1,1,.5,0,0,0,0,true,"");var low=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.ACTION_COST_SENSITIVITY,1));var high=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.ACTION_COST_SENSITIVITY,9));assertTrue(NormalizedUtility.evaluate(c,low,false).score()>NormalizedUtility.evaluate(c,high,false).score());assertEquals(.5,c.energyCost());}
 @Test void inspectorShowsGeneticPerceptionAndRejectedAlternative(){
  var paid=new NormalizedUtility.Candidate("feed","food",Genome17.Primary.RESOURCE,1,1,.5,.6,0,0,0,true,"");
  var blocked=c(1,false);
  var low=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.ACTION_COST_SENSITIVITY,1).with(Genome17.Locus.RISK_TOLERANCE,1));
  var high=GeneticProfile.of(Genome17.baseline().with(Genome17.Locus.ACTION_COST_SENSITIVITY,9).with(Genome17.Locus.RISK_TOLERANCE,9));
  var lowRows=NormalizedUtility.choose(List.of(paid,blocked),low,"feed","food").debug();
  var highRows=NormalizedUtility.choose(List.of(paid,blocked),high,"feed","food").debug();
  var a=lowRows.get(0).getAsJsonObject();var b=highRows.get(0).getAsJsonObject();
  assertEquals(.5,a.get("energyCost").getAsDouble());assertEquals(.5,b.get("energyCost").getAsDouble());
  assertTrue(a.get("perceivedCost").getAsDouble()<b.get("perceivedCost").getAsDouble());
  assertTrue(a.get("perceivedRisk").getAsDouble()>b.get("perceivedRisk").getAsDouble());
  assertTrue(a.get("abortThreshold").getAsDouble()<a.get("startThreshold").getAsDouble());
  assertEquals("unreachable",lowRows.get(1).getAsJsonObject().get("rejection").getAsString());
  assertFalse(lowRows.get(1).getAsJsonObject().get("eligible").getAsBoolean());
 }
}
