package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class UrgentEligibilityRegressionTest {
  private final GeneticProfile genes = GeneticProfile.of(Genome17.legacy(1));
  private NormalizedUtility.Candidate candidate(String action, boolean allowed, boolean urgent) {
    return new NormalizedUtility.Candidate(action, "", Genome17.Primary.SAFETY,
        1, .01, .02, 0, 0, 0, 0, allowed, "real physiological guard").interrupt(urgent);
  }

  @Test void validUrgencyCanInterruptBelowOrdinaryStartAndAbortThresholds() {
    var urgent = candidate("SURFACE", true, true);
    var other = new NormalizedUtility.Candidate("HABITAT", "cell:1", Genome17.Primary.ENVIRONMENT,
        1, 1, 0, 0, 0, 0, 0, true, "available route");
    for (var current : List.of(UtilityEngine.Commitment.empty(),
        new UtilityEngine.Commitment("HABITAT", TargetKey.parse("cell:1"), 100, 1),
        new UtilityEngine.Commitment("SURFACE", TargetKey.parse(""), 100, 1))) {
      var decision = NormalizedUtility.decide(List.of(other, urgent), genes, current,
          new UUID(1,2), 101, new FailedTargetMemory(), false);
      assertNotNull(decision.chosen());
      assertEquals("SURFACE", decision.chosen().candidate().action());
      assertTrue(decision.chosen().score() < decision.chosen().threshold());
    }
  }

  @Test void adaptivePassCannotReintroduceTheOrdinaryThresholdForAnUrgentAction() {
    var state = new BiologicalDecisionState();
    var snapshot = new BiologicalSnapshot(new UUID(1,2), 101, .2, .8, .8, 1, 0, .8,
        "ADULT", 0, genes, "", TargetKey.parse(""), 0, "SWIM", "", "");
    var decision = IntentRegistry.select(snapshot, state, false, List.of(candidate("SURFACE", true, true)));
    assertNotNull(decision.chosen());
    assertEquals("SURFACE", decision.chosen().candidate().action());
    assertTrue(decision.chosen().trace().get("thresholdBypassed").getAsBoolean());
  }

  @Test void urgencyCannotOverrideAbsentCapabilitiesOrUnreachableTargets() {
    var unavailable = candidate("SURFACE", false, true);
    assertFalse(NormalizedUtility.evaluate(unavailable, genes, false).eligible());
    var failures = new FailedTargetMemory();
    failures.fail(TargetKey.parse("cell:7"), 100, "NO_ROUTE");
    var blocked = candidate("FLEE", true, true).target("cell:7", 0, 0);
    var decision = NormalizedUtility.decide(List.of(blocked), genes, UtilityEngine.Commitment.empty(),
        new UUID(1,2), 101, failures, false);
    assertNull(decision.chosen());
  }

  @Test void ordinaryLowMotivationStillCannotStartOrContinueAnAction() {
    assertFalse(NormalizedUtility.evaluate(candidate("REST", true, false), genes, false).eligible());
    assertFalse(NormalizedUtility.evaluate(candidate("REST", true, false), genes, true).eligible());
  }
}
