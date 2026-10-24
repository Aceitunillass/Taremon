package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;

class GoalPriorityTest {
  private NormalizedUtility.Candidate c(String a, Genome17.Primary n, double b, boolean ok) {
    return new NormalizedUtility.Candidate(a, "", n, b, 1, 0, 0, 0, 0, 0, ok, "");
  }

  @Test
  void reproductionCannotEraseHigherValuePhysiologicalActions() {
    var d =
        NormalizedUtility.decide(
            List.of(
                c("COURT", Genome17.Primary.REPRODUCTION, .6, true),
                c("FEED", Genome17.Primary.RESOURCE, 1, true),
                c("HABITAT", Genome17.Primary.ENVIRONMENT, .6, true)),
            GeneticProfile.of(Genome17.baseline()),
            UtilityEngine.Commitment.empty(),
            UUID.randomUUID(),
            100,
            null,
            true);
    assertEquals("FEED", d.chosen().candidate().action());
  }

  @Test
  void impossibleSexDoesNotPreventSurvival() {
    var d =
        NormalizedUtility.decide(
            List.of(
                c("COURT", Genome17.Primary.REPRODUCTION, 1, false),
                c("FEED", Genome17.Primary.RESOURCE, 1, true),
                c("HABITAT", Genome17.Primary.ENVIRONMENT, .6, true)),
            GeneticProfile.of(Genome17.baseline()),
            UtilityEngine.Commitment.empty(),
            UUID.randomUUID(),
            100,
            null,
            true);
    assertEquals("FEED", d.chosen().candidate().action());
  }

  @Test
  void RaisingYoungIsDistinctFromSex() {
    assertEquals(2, GoalPriority.rank(c("INCUBATE", Genome17.Primary.REPRODUCTION, 1, true)));
    assertEquals(1, GoalPriority.rank(c("COURT", Genome17.Primary.REPRODUCTION, 1, true)));
  }
}
