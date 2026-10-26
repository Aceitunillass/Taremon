package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import net.minecraft.nbt.*;

/** Persistent commitment state; deserializing it never changes organism/lifecycle/genome. */
public final class BiologicalDecisionState {
  public UtilityEngine.Commitment commitment = UtilityEngine.Commitment.empty();
  public final FailedTargetMemory failures = new FailedTargetMemory();
  public final AdaptiveExperience adaptation = new AdaptiveExperience();
  public final TargetHabituation habituation = new TargetHabituation();
  public final AnimalBrain brain = new AnimalBrain(this);
  public long decisions;
  public ActionOutcome lastOutcome;
  public double continuationHealth = Double.NaN;
  public String continuationPhase = "";
  public long completedCommitId = -1;
  private long commitmentSequence;

  public void accept(NormalizedUtility.Evaluation e, long now) {
    commitmentSequence = Math.max(commitmentSequence, commitment.id());
    if (e == null) {
      commitment = UtilityEngine.Commitment.empty();
      completedCommitId = -1;
      return;
    }
    var c = e.candidate();
    var key = TargetKey.parse(c.target());
    if (brain.failed(commitment)
        || completedCommitId == commitment.id()
        || !commitment.action().equals(c.action())
        || !commitment.target().equals(key))
      commitment = new UtilityEngine.Commitment(c.action(), key, now,
          commitmentSequence = Math.incrementExact(commitmentSequence));
  }

  public void outcome(ActionOutcome outcome, long now, java.util.UUID id) {
    outcome(outcome, now, id, true);
  }

  /** Verification is not itself a biological reward; measured body outcomes retain learning. */
  public void outcome(ActionOutcome outcome, long now, java.util.UUID id, boolean measured) {
    outcome(brain.outcomeSource(outcome), outcome, now, id, measured);
  }

  /** Async body/scene adapters can retain their source; an old task never completes a replacement. */
  public void outcome(UtilityEngine.Commitment source, ActionOutcome outcome,
      long now, java.util.UUID id, boolean measured) {
    if (!adaptation.outcome(outcome, now, id)) return;
    lastOutcome = outcome;
    if ((outcome.kind() == ActionOutcome.Kind.SUCCESS
            || outcome.kind() == ActionOutcome.Kind.PARTIAL_SUCCESS)
        && outcome.action().equals("INVESTIGATE")
        && outcome.target() instanceof TargetKey.EntityTarget target)
      habituation.contact(target.id(), now);
    if (outcome.kind() == ActionOutcome.Kind.SUCCESS
        && source == commitment
        && outcome.action().equals(commitment.action())
        && outcome.target().equals(commitment.target())) completedCommitId = commitment.id();
    switch (outcome.kind()) {
      case FAIL_TARGET, FAIL_ROUTE, STALE -> failures.fail(outcome.target(), now, outcome.reason());
      case SUCCESS, PARTIAL_SUCCESS -> failures.success(outcome.target());
      default -> {}
    }
    double reward =
        switch (outcome.kind()) {
          case FAIL_ROUTE -> -.35;
          case FAIL_TARGET, STALE -> -.15;
          case FAIL_COST -> -.20;
          case FAIL_THREAT, CANCEL_HARD_INTERRUPT -> outcome.damageReceived() > 0 ? -.45 : 0;
          case SUCCESS, PARTIAL_SUCCESS ->
              switch (outcome.action()) {
                case "COURT", "LAY_BROOD", "CLONAL_BROOD", "NEST" -> .45;
                case "SHELL_SEARCH" -> .50;
                case "SAFE", "ESCAPE", "DEFEND_BROOD", "DEFEND" -> .55;
                default -> outcome.benefitReceived() > 0 ? .60 : .30;
              };
          default -> 0;
        };
    if (measured && reward != 0)
      com.taremon.anchorlib.biology.extension.BiologyExtensions.event(
          id,
          new com.taremon.anchorlib.biology.extension.BiologyExtensions.Event(
              outcome.action(), outcome.target().encoded(), reward, now));
  }

  public void save(CompoundTag owner) {
    var t = new CompoundTag();
    t.putInt("Version", 1);
    if (Double.isFinite(continuationHealth)) t.putDouble("ContinuationHealth", continuationHealth);
    t.putString("ContinuationPhase", continuationPhase);
    t.putLong("CompletedCommitId", completedCommitId);
    t.putString("Action", commitment.action());
    t.putString("Target", commitment.target().encoded());
    t.putLong("Started", commitment.started());
    t.putLong("Id", commitment.id());
    t.putLong("CommitmentSequence", Math.max(commitmentSequence, commitment.id()));
    var execution = brain.save();
    if (!execution.isEmpty()) t.put("ExecutionLifecycle", execution);
    t.put("Failures", failures.save());
    t.put("AdaptiveExperience", adaptation.save());
    t.put("TargetHabituation", habituation.save());
    owner.put("DecisionPipeline", t);
  }

  public void load(CompoundTag owner, String action, String target, long now) {
    var t = owner.getCompound("DecisionPipeline");
    brain.reset();
    lastOutcome = null;
    adaptation.load(t.getCompound("AdaptiveExperience"));
    habituation.load(t.getCompound("TargetHabituation"));
    failures.load(t.getCompound("Failures"));
    continuationHealth =
        t.contains("ContinuationHealth") ? t.getDouble("ContinuationHealth") : Double.NaN;
    continuationPhase = t.getString("ContinuationPhase");
    completedCommitId = t.contains("CompletedCommitId") ? t.getLong("CompletedCommitId") : -1;
    if (t.getInt("Version") == 1) {
      commitment =
          new UtilityEngine.Commitment(
              t.getString("Action"),
              TargetKey.parse(t.getString("Target")),
              Math.min(now, Math.max(0, t.getLong("Started"))),
              Math.max(0, t.getLong("Id")));
    } else commitment = new UtilityEngine.Commitment(action, TargetKey.parse(target), now, 0);
    // Additive metadata, with legacy v1 tags deriving the sequence from their active Id.
    commitmentSequence = Math.max(commitment.id(), Math.max(0, t.getLong("CommitmentSequence")));
    brain.restore(t.getCompound("ExecutionLifecycle"), now);
  }
}
