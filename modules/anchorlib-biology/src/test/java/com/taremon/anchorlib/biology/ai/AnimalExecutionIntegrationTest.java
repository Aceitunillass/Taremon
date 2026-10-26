package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AnimalExecutionIntegrationTest {
  private final UUID id = new UUID(303, 1);
  private BiologicalDecisionState state() {
    var s = new BiologicalDecisionState();
    s.commitment = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), 0, 1);
    return s;
  }
  private ActionExecution.State lifecycle(BiologicalDecisionState s) {
    return s.brain.execution().orElseThrow().state();
  }

  @Test void onePhysicalMotorPerCommitmentAndSimulationCycle() {
    var s = state();
    var motors = new AtomicInteger();
    for (int i = 0; i < 4; i++)
      assertEquals(GoalExecution.Status.RUNNING,
          s.brain.pulse(id, 20, 0, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why)));
    assertEquals(1, motors.get());
    assertEquals(1, s.brain.pulses);
    assertEquals(ActionExecution.State.RUNNING, lifecycle(s));
    s.brain.pulse(id, 21, 0, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why));
    assertEquals(2, motors.get());
  }

  @Test void idleDoesNotInventAnObjectiveAndIsAlsoDeduplicated() {
    var s = new BiologicalDecisionState();
    var motors = new AtomicInteger();
    for (int i = 0; i < 3; i++) {
      s.accept(null, 20);
      s.brain.pulse(id, 20, 0, () -> fail("No objective guard"), motors::incrementAndGet,
          () -> fail("No objective completion"), why -> fail(why));
    }
    assertEquals(1, motors.get());
    assertTrue(s.brain.execution().isEmpty());
  }

  @Test void suspensionStopsTheMotorAndFreezesOnlyTheExistingApproachWatchdog() {
    var s = state();
    var motors = new AtomicInteger();
    s.brain.pulse(id, 0, 5, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why));
    assertTrue(s.brain.suspend(10, "physical emergency"));
    s.brain.pulse(id, 1000, 5, () -> fail("No paused guard"), () -> fail("No paused motor"),
        () -> fail("No paused verification"), why -> fail(why));
    assertEquals(ActionExecution.State.SUSPENDED, lifecycle(s));
    assertNull(s.lastOutcome);
    assertTrue(s.brain.resume(1000, () -> true));
    s.brain.pulse(id, 1000, 5, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why));
    s.brain.pulse(id, 1189, 5, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why));
    assertEquals(GoalExecution.Status.FAILURE,
        s.brain.pulse(id, 1190, 5, () -> "READY", () -> fail("Stalled motor"), () -> false, why -> {}));
    assertEquals(ActionOutcome.Kind.FAIL_ROUTE, s.lastOutcome.kind());
    assertEquals(3, motors.get());
  }

  @Test void aLostSuspendedTargetAbortsWithoutInventingDamageOrTraining() {
    var s = state();
    s.brain.pulse(id, 1, 1, () -> "READY", () -> {}, () -> false, why -> fail(why));
    assertTrue(s.brain.suspend(2, "temporary interruption"));
    var checks = new AtomicInteger();
    assertFalse(s.brain.resume(3, () -> { checks.incrementAndGet(); return false; }));
    assertEquals(ActionExecution.State.ABORTED, lifecycle(s));
    assertTrue(s.brain.failed(s.commitment));
    assertEquals(1, checks.get());
    assertEquals(GoalExecution.Status.FAILURE,
        s.brain.pulse(id, 4, 0, () -> fail("Terminal guard"), () -> fail("Terminal motor"),
            () -> false, why -> fail("No fabricated physical failure")));
    assertNull(s.lastOutcome);
    assertEquals(0, s.adaptation.updates());
    assertTrue(s.failures.entries().isEmpty());
  }

  @Test void guardReplacementCannotExecuteOrRewardTheOldTaskAndNewUrgencyCanRunImmediately() {
    var s = state();
    var next = new UtilityEngine.Commitment("FLEE", TargetKey.parse("cell:2"), 20, 2);
    s.brain.pulse(id, 20, 0, () -> { s.commitment = next; return "READY"; },
        () -> fail("Old task must not run"), () -> fail("Old task must not verify"), why -> fail(why));
    assertNull(s.lastOutcome);
    var motors = new AtomicInteger();
    s.brain.pulse(id, 20, 0, () -> "READY", motors::incrementAndGet, () -> false, why -> fail(why));
    assertEquals(1, motors.get());
  }

  @Test void motorReplacementSkipsVerificationAndDoesNotAttributeAnOutcomeToTheReplacement() {
    var s = state();
    s.brain.pulse(id, 20, 0, () -> "READY",
        () -> s.commitment = new UtilityEngine.Commitment("FLEE", TargetKey.parse("cell:2"), 20, 2),
        () -> fail("Replacement must not be verified as the old task"), why -> fail(why));
    assertNull(s.lastOutcome);
    assertEquals("FLEE", s.commitment.action());
  }

  @Test void synchronousSuspensionDuringMotorDoesNotCompleteTheGoal() {
    var s = state();
    s.brain.pulse(id, 20, 0, () -> "READY", () -> {
          assertTrue(s.brain.motorActive());
          assertTrue(s.brain.suspend(20, "scene owns motor"));
          assertFalse(s.brain.motorActive());
        },
        () -> fail("Scene takeover skips old verification"), why -> fail(why));
    assertEquals(ActionExecution.State.SUSPENDED, lifecycle(s));
    assertNull(s.lastOutcome);
  }

  @Test void synchronousAbortDuringValidationDoesNotExecuteOrCreateFailureLearning() {
    var s = state();
    assertEquals(GoalExecution.Status.FAILURE,
        s.brain.pulse(id, 20, 0, () -> { s.brain.abort(20, "objective withdrawn"); return "READY"; },
            () -> fail("Aborted motor"), () -> false, why -> fail("Cancellation is not a failed route")));
    assertEquals(ActionExecution.State.ABORTED, lifecycle(s));
    assertNull(s.lastOutcome);
  }

  @Test void measuredCompletionBeforePulseAndAfterReloadDoesNotRepeatTheMotorOrReward() {
    var s = state();
    s.outcome(new ActionOutcome("FEED", s.commitment.target(), ActionOutcome.Kind.SUCCESS,
        1, .01, .2, 0, "paid contact"), 10, id);
    long updates = s.adaptation.updates();
    var tag = new net.minecraft.nbt.CompoundTag();
    s.save(tag);
    var copy = new BiologicalDecisionState();
    copy.load(tag, "", "", 10);
    assertEquals(GoalExecution.Status.SUCCESS,
        copy.brain.pulse(id, 10, 0, () -> fail("Already completed"), () -> fail("Already paid"),
            () -> fail("Already verified"), why -> fail(why)));
    assertEquals(ActionExecution.State.COMPLETED, lifecycle(copy));
    assertEquals(updates, copy.adaptation.updates());
  }

  @Test void recursivePulseIsAnExplicitTerminalErrorRatherThanADuplicateMotor() {
    var s = state();
    assertThrows(IllegalStateException.class, () -> s.brain.pulse(id, 20, 0, () -> "READY",
        () -> s.brain.pulse(id, 20, 0, () -> "READY", () -> fail("Nested motor"), () -> true, why -> {}),
        () -> false, why -> {}));
    assertEquals(ActionExecution.State.FAILED, lifecycle(s));
    assertEquals(GoalExecution.Status.FAILURE,
        s.brain.pulse(id, 21, 0, () -> fail("Terminal guard"), () -> fail("Terminal retry"), () -> false, why -> {}));
  }

  @Test void resettingDuringTheMotorDoesNotVerifyAnExecutionTheOwnerHasDiscarded() {
    var s = state();
    s.brain.pulse(id, 20, 0, () -> "READY", s.brain::reset,
        () -> fail("Discarded execution"), why -> fail(why));
    assertTrue(s.brain.execution().isEmpty());
    assertNull(s.lastOutcome);
  }

  @Test void anOldOutcomeCannotCompleteANewIdentityWithTheSameActionAndTarget() {
    for (boolean synchronous : new boolean[] {true, false}) {
      var s = state();
      var old = s.commitment;
      var next = new UtilityEngine.Commitment(old.action(), old.target(), 20, 2);
      var outcome = new ActionOutcome(old.action(), old.target(), ActionOutcome.Kind.SUCCESS,
          1, .01, .2, 0, "old task paid contact");
      if (synchronous) s.brain.pulse(id, 20, 0, () -> "READY", () -> {
        s.commitment = next;
        s.outcome(outcome, 20, id);
      }, () -> fail("Do not verify replacement as old work"), why -> fail(why));
      else {
        s.commitment = next;
        s.outcome(old, outcome, 20, id, true);
      }
      assertNotEquals(next.id(), s.completedCommitId);
      assertEquals(1, s.adaptation.updates(), "The real old payment still has learning evidence");
      var calls = new AtomicInteger();
      s.brain.pulse(id, 21, 0, () -> "READY", calls::incrementAndGet, () -> false, why -> fail(why));
      assertEquals(1, calls.get(), "The replacement has not been falsely completed");
    }
  }
}
