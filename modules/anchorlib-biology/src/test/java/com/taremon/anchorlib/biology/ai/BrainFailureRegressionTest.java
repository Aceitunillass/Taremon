package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BrainFailureRegressionTest {
  @Test void failedCommitmentDoesNotRepeatRecoveryOrInflateFailureMemoryUntilReselected() {
    var s = new BiologicalDecisionState();
    var target = TargetKey.parse("cell:17");
    var id = new UUID(51,1);
    s.commitment = new UtilityEngine.Commitment("FORAGE", target, 0, 1);
    var recoveries = new AtomicInteger();
    assertEquals(GoalExecution.Status.FAILURE, s.brain.pulse(id, 1, 1,
        () -> "TARGET_LOST", () -> fail("No motor on invalid goal"), () -> false, why -> recoveries.incrementAndGet()));
    var outcome = s.lastOutcome;
    for (long now : new long[] {2, 20, 100, 401}) {
      assertEquals(GoalExecution.Status.FAILURE, s.brain.pulse(id, now, 1,
          () -> "TARGET_LOST", () -> fail("No repeated motor"), () -> false, why -> recoveries.incrementAndGet()));
      assertSame(outcome, s.lastOutcome);
      assertEquals(1, s.failures.entries().get(target).count());
    }
    assertEquals(1, recoveries.get());
    var proposal = new NormalizedUtility.Candidate("FORAGE", "cell:17",
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
        1, 1, 0, 0, 0, 0, 0, true, "available again");
    s.accept(NormalizedUtility.evaluate(proposal,
        com.taremon.anchorlib.biology.genetics.GeneticProfile.of(
            com.taremon.anchorlib.biology.genetics.Genome17.baseline()), false), 402);
    assertEquals(2, s.commitment.id());
    assertEquals(402, s.commitment.started());
    assertEquals(GoalExecution.Status.RUNNING, s.brain.pulse(id, 402, 1,
        () -> "READY", () -> {}, () -> false, why -> fail(why)));
  }

}
