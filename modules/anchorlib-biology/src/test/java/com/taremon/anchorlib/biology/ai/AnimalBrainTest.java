package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

class AnimalBrainTest {
  private final UUID id = new UUID(51, 1), target = new UUID(51, 2);

  private BiologicalDecisionState state(String action) {
    var s = new BiologicalDecisionState();
    s.commitment = new UtilityEngine.Commitment(action, new TargetKey.EntityTarget(target), 0, 1);
    return s;
  }

  @Test
  void everyAdapterSharesFailureMemoryAndSingleOutcome() {
    for (String action : List.of("HUNT", "COURT", "SEEK_SUPPORT", "FORAGE", "EXPLORE")) {
      var s = state(action);
      var calls = new AtomicInteger();
      s.brain.pulse(id, 0, 5, () -> "READY", () -> {}, () -> false, why -> calls.incrementAndGet());
      assertEquals(
          GoalExecution.Status.FAILURE,
          s.brain.pulse(
              id, 200, 5, () -> "READY", () -> {}, () -> false, why -> calls.incrementAndGet()));
      assertEquals(1, calls.get());
      assertEquals(ActionOutcome.Kind.FAIL_ROUTE, s.lastOutcome.kind());
      assertTrue(s.failures.blocked(new TargetKey.EntityTarget(target), 201));
    }
  }

  @Test
  void physicalContactCompletionUsesSharedHabituationAndSurvivesSave() {
    var s = state("INVESTIGATE");
    s.brain.pulse(id, 60, 0, () -> "READY", () -> {}, () -> true, why -> fail(why));
    assertEquals(ActionOutcome.Kind.SUCCESS, s.lastOutcome.kind());
    assertEquals(.1, s.habituation.novelty(target, 60), 1e-9);
    var tag = new net.minecraft.nbt.CompoundTag();
    s.save(tag);
    var copy = new BiologicalDecisionState();
    copy.load(tag, "", "", 60);
    assertEquals(.1, copy.habituation.novelty(target, 60), 1e-9);
  }

  @Test
  void motorReplacementCannotBePunishedOrRewardedAsOldGoal() {
    var s = state("HUNT");
    s.brain.pulse(
        id,
        0,
        0,
        () -> "READY",
        () -> s.commitment = new UtilityEngine.Commitment("FLEE", TargetKey.parse(""), 0, 2),
        () -> true,
        why -> fail(why));
    assertNull(s.lastOutcome);
    assertEquals("FLEE", s.commitment.action());
  }

  @Test
  void replacementWithReusedIdStartsFreshAndHandlingHasNoDeadline() {
    var s = state("HUNT");
    s.brain.pulse(id, 0, 5, () -> "READY", () -> {}, () -> false, why -> fail(why));
    s.commitment = new UtilityEngine.Commitment("HUNT", new TargetKey.EntityTarget(target), 200, 1);
    assertEquals(
        GoalExecution.Status.RUNNING,
        s.brain.pulse(id, 200, 5, () -> "READY", () -> {}, () -> false, why -> fail(why)));
    for (long time : new long[] {220, 2000, 10000})
      assertEquals(
          GoalExecution.Status.RUNNING,
          s.brain.pulse(id, time, 0, () -> "READY", () -> {}, () -> false, why -> fail(why)));
  }

  @Test
  void boundedAttentionRotatesAndKeepsTheCommittedTarget() {
    var seen = new HashSet<Integer>();
    var input = java.util.stream.IntStream.range(0, 80).boxed().toList();
    for (int n = 0; n < 80; n++) {
      var checked = new AtomicInteger();
      var selected =
          LocalAttention.select(
              input,
              id,
              n * 40L,
              x -> x == 79 ? 0 : 1,
              Integer::doubleValue,
              x -> {
                checked.incrementAndGet();
                return true;
              });
      assertTrue(checked.get() <= 16);
      assertTrue(selected.contains(79));
      seen.addAll(selected);
    }
    assertEquals(80, seen.size());
  }

  @Test
  void habituationDoesNotStripCircadianOrEmergencyMetadata() {
    var s = state("INVESTIGATE");
    s.habituation.contact(target, 0);
    var candidate =
        new NormalizedUtility.Candidate(
                "INVESTIGATE",
                target.toString(),
                Genome17.Primary.ENVIRONMENT,
                1,
                1,
                0,
                0,
                0,
                0,
                0,
                true,
                "")
            .circadian("NIGHT", "WEAK", .8)
            .ambient(true);
    var snap =
        new BiologicalSnapshot(
            id,
            20,
            .1,
            .9,
            .8,
            1,
            0,
            .8,
            "ADULT",
            0,
            GeneticProfile.of(Genome17.baseline()),
            "",
            TargetKey.parse(""),
            0,
            "SWIM",
            "",
            "");
    var result = IntentRegistry.select(snap, s, true, List.of(candidate));
    var actual = result.evaluations().getFirst().candidate();
    assertEquals("NIGHT", actual.circadianPhase());
    assertTrue(actual.ambient());
    assertTrue(actual.urgency() < .2);
  }

  @Test
  void alreadySatisfiedRestDoesNotGenerateFreePsychologyRewards() throws Exception {
    var events = new AtomicInteger();
    var unique = new UUID(-51, -99);
    var extension =
        new com.taremon.anchorlib.biology.extension.BiologyExtensions.Extension() {
          public String id() {
            return "verified-no-free-reward-051";
          }

          public void event(
              UUID organism,
              com.taremon.anchorlib.biology.extension.BiologyExtensions.Event event) {
            if (organism.equals(unique)) events.incrementAndGet();
          }
        };
    com.taremon.anchorlib.biology.extension.BiologyExtensions.register(extension);
    try {
      var state = state("REST");
      state.brain.pulse(unique, 20, 0, () -> "READY", () -> {}, () -> true, why -> fail(why));
      assertEquals(ActionOutcome.Kind.SUCCESS, state.lastOutcome.kind());
      assertEquals(0, events.get());
      state.outcome(
          new ActionOutcome(
              "FEED", TargetKey.parse(""), ActionOutcome.Kind.SUCCESS, 20, 0, .2, 0, "paid intake"),
          40,
          unique);
      assertEquals(1, events.get());
    } finally {
      var field =
          com.taremon.anchorlib.biology.extension.BiologyExtensions.class.getDeclaredField(
              "EXTENSIONS");
      field.setAccessible(true);
      ((java.util.List<?>) field.get(null)).remove(extension);
    }
  }
}
