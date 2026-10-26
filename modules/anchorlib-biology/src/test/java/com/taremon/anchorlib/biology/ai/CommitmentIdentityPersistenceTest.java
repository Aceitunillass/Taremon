package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class CommitmentIdentityPersistenceTest {
  private final UUID id = new UUID(303, 2);
  private NormalizedUtility.Evaluation action(String name) {
    return NormalizedUtility.evaluate(new NormalizedUtility.Candidate(name, "cell:1",
        Genome17.Primary.RESOURCE, 1, 1, 0, 0, 0, 0, 0, true, ""),
        GeneticProfile.of(Genome17.baseline()), false);
  }
  private CompoundTag legacy(long activeId) {
    var owner = new CompoundTag();
    var t = new CompoundTag();
    t.putInt("Version", 1);
    t.putString("Action", "FEED");
    t.putString("Target", "cell:1");
    t.putLong("Started", 0);
    t.putLong("Id", activeId);
    owner.put("DecisionPipeline", t);
    return owner;
  }
  private BiologicalDecisionState reload(BiologicalDecisionState s, long now) {
    var owner = new CompoundTag();
    s.save(owner);
    assertEquals(1, owner.getCompound("DecisionPipeline").getInt("Version"));
    var copy = new BiologicalDecisionState();
    copy.load(owner, "", "", now);
    return copy;
  }

  @Test void clearingAndReloadingAnObjectiveNeverRecyclesItsIdentity() {
    var s = new BiologicalDecisionState();
    s.accept(action("FEED"), 0);
    assertEquals(1, s.commitment.id());
    s.accept(null, 1);
    var copy = reload(s, 1);
    assertTrue(copy.commitment.action().isEmpty());
    copy.accept(action("FEED"), 2);
    assertEquals(2, copy.commitment.id());
  }

  @Test void oldVersionOneTagsInferTheSequenceFromTheirActiveIdentity() {
    var s = new BiologicalDecisionState();
    s.load(legacy(41), "", "", 100);
    s.accept(null, 101);
    s.accept(action("REST"), 102);
    assertEquals(42, s.commitment.id());
  }

  @Test void aMissingLegacyPipelineStillStartsAValidFirstIdentity() {
    var s = new BiologicalDecisionState();
    s.load(new CompoundTag(), "REST", "", 0);
    s.accept(action("FEED"), 1);
    assertEquals(1, s.commitment.id());
  }

  @Test void aRejectedExecutorCannotRecycleTheIdentityItAlreadyAllocated() {
    var s = new BiologicalDecisionState();
    s.accept(action("REST"), 0);
    var previous = s.commitment;
    var proposed = action("FEED");
    assertNull(IntentRegistry.execute(s, id, 10,
        new NormalizedUtility.Decision(proposed, List.of(proposed)), c -> "READY", c -> false));
    assertSame(previous, s.commitment);
    s.accept(null, 11);
    s.accept(action("FEED"), 12);
    assertEquals(3, s.commitment.id());
  }

  @Test void anExhaustedIdentitySpaceFailsExplicitlyInsteadOfWrapping() {
    var owner = legacy(1);
    owner.getCompound("DecisionPipeline").putLong("CommitmentSequence", Long.MAX_VALUE);
    var s = new BiologicalDecisionState();
    s.load(owner, "", "", 0);
    var previous = s.commitment;
    assertThrows(ArithmeticException.class, () -> s.accept(action("REST"), 1));
    assertSame(previous, s.commitment);
  }

  @Test void loadingAnotherTimelineDoesNotLeakThePreviousSequence() {
    var s = new BiologicalDecisionState();
    s.load(legacy(100), "", "", 0);
    s.load(legacy(5), "", "", 0);
    s.accept(action("REST"), 1);
    assertEquals(6, s.commitment.id());
  }

  @Test void failedExecutionSurvivesReloadWithoutRetryingTheMotorOrRetraining() {
    var s = new BiologicalDecisionState();
    s.accept(action("FEED"), 0);
    s.brain.pulse(id, 1, 1, () -> "TARGET_LOST", () -> fail("Invalid motor"), () -> false, why -> {});
    var copy = reload(s, 2);
    assertEquals(ActionExecution.State.FAILED, copy.brain.execution().orElseThrow().state());
    assertEquals(GoalExecution.Phase.FAILED, copy.brain.phase());
    long learned = copy.adaptation.updates();
    assertEquals(GoalExecution.Status.FAILURE,
        copy.brain.pulse(id, 3, 1, () -> fail("Terminal guard"), () -> fail("No replay"), () -> false,
            why -> fail("No duplicate recovery")));
    assertEquals(learned, copy.adaptation.updates());
    assertEquals(1, copy.failures.entries().get(TargetKey.parse("cell:1")).count());
    copy.accept(action("FEED"), 4);
    assertEquals(2, copy.commitment.id());
  }

  @Test void aSuspendedGoalRequiresFreshSelectionAfterReloadRatherThanBlindResume() {
    var s = new BiologicalDecisionState();
    s.accept(action("FEED"), 0);
    s.brain.pulse(id, 1, 0, () -> "READY", () -> {}, () -> false, why -> fail(why));
    s.brain.suspend(2, "scene");
    var copy = reload(s, 3);
    assertEquals(ActionExecution.State.ABORTED, copy.brain.execution().orElseThrow().state());
    copy.brain.pulse(id, 4, 0, () -> fail("No unchecked route"), () -> fail("No replay"),
        () -> false, why -> fail("No invented route failure"));
    assertNull(copy.lastOutcome);
    copy.accept(action("FEED"), 5);
    assertEquals(2, copy.commitment.id());
  }

  @Test void staleLifecycleMetadataCannotCompleteOrPoisonAnotherCommitment() {
    var s = new BiologicalDecisionState();
    s.accept(action("FEED"), 0);
    s.brain.pulse(id, 1, 0, () -> "READY", () -> {}, () -> false, why -> fail(why));
    var owner = new CompoundTag();
    s.save(owner);
    owner.getCompound("DecisionPipeline").getCompound("ExecutionLifecycle").putString("State", "COMPLETED");
    owner.getCompound("DecisionPipeline").getCompound("ExecutionLifecycle").putLong("Id", 99);
    var copy = new BiologicalDecisionState();
    copy.load(owner, "", "", 2);
    assertTrue(copy.brain.execution().isEmpty());
    var count = new java.util.concurrent.atomic.AtomicInteger();
    copy.brain.pulse(id, 3, 0, () -> "READY", count::incrementAndGet, () -> false, why -> fail(why));
    assertEquals(1, count.get());
  }

  @Test void runningGoalCannotRepeatItsPaidCycleImmediatelyAfterReload() {
    var s = new BiologicalDecisionState();
    s.accept(action("FEED"), 0);
    s.brain.pulse(id, 20, 0, () -> "READY", () -> {}, () -> false, why -> fail(why));
    var copy = reload(s, 20);
    copy.brain.pulse(id, 20, 0, () -> fail("Same saved cycle"), () -> fail("Duplicate paid cycle"),
        () -> false, why -> fail(why));
    var count = new java.util.concurrent.atomic.AtomicInteger();
    copy.brain.pulse(id, 21, 0, () -> "READY", count::incrementAndGet, () -> false, why -> fail(why));
    assertEquals(1, count.get());
  }
}
