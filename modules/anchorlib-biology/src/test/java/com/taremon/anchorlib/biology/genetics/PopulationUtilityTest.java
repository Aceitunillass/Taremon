package com.taremon.anchorlib.biology.genetics;
import com.taremon.anchorlib.biology.genetics.PopulationGenetics;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PopulationUtilityTest {
 private static NormalizedUtility.Candidate candidate(boolean allowed){return new NormalizedUtility.Candidate("MIGRATE","4",Genome17.Primary.ENVIRONMENT,.9,.9,.15,.1,.25,.05,0,allowed,"connected loaded water");}
 @Test void decisionUsesAllWeightedCohortsAndPreservesCachedExpression(){var genes=new PopulationGenetics(34);var cohorts=genes.cohorts();var candidate=candidate(true);double expected=cohorts.stream().mapToDouble(c->c.fraction()*NormalizedUtility.evaluate(candidate,c.profile(),false).score()).sum();var decision=genes.choose(List.of(candidate),"","");assertEquals(expected,decision.evaluations().getFirst().score(),1e-12);assertTrue(decision.chosen()!=null);for(int i=0;i<cohorts.size();i++)assertSame(cohorts.get(i).profile(),genes.cohorts().get(i).profile());var incoming=new PopulationGenetics(36);genes.mix(incoming,.1);for(var c:cohorts)assertSame(c.profile(),genes.cohorts().stream().filter(x->x.genome().equals(c.genome())).findFirst().orElseThrow().profile());}
 @Test void aggregateHardGateOverridesEveryGenomeAndAllScoresStayNormalized(){var genes=new PopulationGenetics(9);for(int i=0;i<50;i++){var decision=genes.choose(List.of(candidate(false)),"MIGRATE","4");assertNull(decision.chosen());assertEquals(0,decision.evaluations().getFirst().score());assertFalse(decision.evaluations().getFirst().eligible());}var decision=genes.choose(List.of(candidate(true)),"MIGRATE","4");assertTrue(decision.evaluations().getFirst().score()>=0&&decision.evaluations().getFirst().score()<=1);assertTrue(genes.metabolicEfficiency()>=.8&&genes.metabolicEfficiency()<=1.2);}
}
