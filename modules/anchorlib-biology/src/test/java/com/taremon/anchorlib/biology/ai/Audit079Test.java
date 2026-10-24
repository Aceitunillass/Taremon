package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class Audit079Test {
  @Test
  void completedCommitmentDoesNotExecuteMotorAgain() {
    var s = new BiologicalDecisionState();
    s.commitment = new UtilityEngine.Commitment("INVESTIGATE", TargetKey.parse("cell:1"), 0, 1);
    var n = new AtomicInteger();
    var id = new UUID(79, 1);
    assertEquals(
        GoalExecution.Status.SUCCESS,
        s.brain.pulse(id, 1, 0, () -> "READY", n::incrementAndGet, () -> true, x -> fail(x)));
    assertEquals(
        GoalExecution.Status.SUCCESS,
        s.brain.pulse(id, 2, 0, () -> "READY", n::incrementAndGet, () -> true, x -> fail(x)));
    assertEquals(1, n.get());
    s.commitment = new UtilityEngine.Commitment("INVESTIGATE", TargetKey.parse("cell:1"), 3, 2);
    s.brain.pulse(id, 3, 0, () -> "READY", n::incrementAndGet, () -> true, x -> fail(x));
    assertEquals(2, n.get());
  }

  @Test
  void resumedExecutionClearsPreviousFailureInMind() {
    var e = new GoalExecution();
    e.tick("HUNT", "a", 1, 0, () -> "TARGET_LOST", () -> {}, () -> false);
    assertEquals("TARGET_LOST", e.failure());
    e.tick("HUNT", "a", 2, 0, () -> "READY", () -> {}, () -> false);
    assertEquals("", e.failure());
  }

  @Test
  void unknownDistanceCannotSkipApproachWatchdog() {
    var e = new GoalExecution();
    e.tick("HUNT", "a", 1, Double.POSITIVE_INFINITY, () -> "READY", () -> {}, () -> false);
    assertEquals(
        GoalExecution.Status.FAILURE,
        e.tick("HUNT", "a", 201, Double.POSITIVE_INFINITY, () -> "READY", () -> {}, () -> false));
    assertEquals("APPROACH_STALLED", e.failure());
  }

  @Test
  void invalidDistanceCannotRunMotor() {
    var e = new GoalExecution();
    var n = new AtomicInteger();
    assertEquals(
        GoalExecution.Status.FAILURE,
        e.tick("HUNT", "a", 1, Double.NaN, () -> "READY", n::incrementAndGet, () -> true));
    assertEquals(0, n.get());
  }

  @Test
  void sensoryMetadataIsSampledOncePerCandidateAndSightRemainsBudgeted() {
    var values = new ArrayList<Integer>();
    for (int i = 99; i >= 0; i--) values.add(i);
    var priorities = new AtomicInteger();
    var distances = new AtomicInteger();
    var los = new AtomicInteger();
    var chosen =
        LocalAttention.select(
            values,
            new UUID(79, 1),
            0,
            i -> {
              priorities.incrementAndGet();
              return i % 2;
            },
            i -> {
              distances.incrementAndGet();
              return i;
            },
            i -> {
              los.incrementAndGet();
              return true;
            });
    assertEquals(100, priorities.get());
    assertEquals(100, distances.get());
    assertEquals(16, los.get());
    assertEquals(List.of(0, 2, 4, 6, 8, 10, 12, 14), chosen.subList(0, 8));
  }
}
