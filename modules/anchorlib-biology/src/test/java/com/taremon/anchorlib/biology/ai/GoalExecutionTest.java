package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.atomic.AtomicInteger;

class GoalExecutionTest {
  @Test
  void motorFailureCannotBeReportedAsCompletedAnimation() {
    var e = new GoalExecution();
    assertEquals(
        GoalExecution.Status.FAILURE,
        e.tick("FEED", "x", 0, 0, () -> "READY", () -> {}, () -> "NO_FINITE_FOOD", () -> true));
    assertEquals(GoalExecution.Phase.FAILED, e.phase());
  }

  @Test
  void lostTargetCannotRunAnEffector() {
    var e = new GoalExecution();
    var n = new AtomicInteger();
    assertEquals(
        GoalExecution.Status.FAILURE,
        e.tick("HUNT", "prey", 0, 2, () -> "TARGET_LOST", n::incrementAndGet, () -> false));
    assertEquals(0, n.get());
  }

  @Test
  void stalledApproachFailsButProgressAndInterruptsRemainPossible() {
    var e = new GoalExecution();
    var n = new AtomicInteger();
    for (int t = 0; t < 200; t += 20)
      assertEquals(
          GoalExecution.Status.RUNNING,
          e.tick("HUNT", "prey", t, 5, () -> "READY", n::incrementAndGet, () -> false));
    assertEquals(
        GoalExecution.Status.FAILURE,
        e.tick("HUNT", "prey", 200, 5, () -> "READY", n::incrementAndGet, () -> false));
    assertEquals(
        GoalExecution.Status.RUNNING,
        e.tick("FLEE", "", 200, 5, () -> "READY", n::incrementAndGet, () -> false));
    assertEquals(
        GoalExecution.Status.RUNNING,
        e.tick("FLEE", "", 380, 4, () -> "READY", n::incrementAndGet, () -> false));
    assertEquals(
        GoalExecution.Status.RUNNING,
        e.tick("FLEE", "", 560, 3, () -> "READY", n::incrementAndGet, () -> false));
  }

  @Test
  void pauseDoesNotExpireApproachAndHandlingHasNoArbitraryDeadline() {
    var e = new GoalExecution();
    for (int i = 0; i < 100; i++)
      assertEquals(
          GoalExecution.Status.RUNNING,
          e.tick("HUNT", "x", 0, 3, () -> "READY", () -> {}, () -> false));
    for (int t = 1; t < 10000; t += 40)
      assertEquals(
          GoalExecution.Status.RUNNING,
          e.tick("DRILL", "x", t, 0, () -> "READY", () -> {}, () -> false));
    assertEquals(
        GoalExecution.Status.SUCCESS,
        e.tick("DRILL", "x", 10001, 0, () -> "READY", () -> {}, () -> true));
  }
}
