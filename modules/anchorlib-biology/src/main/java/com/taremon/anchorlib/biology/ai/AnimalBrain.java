package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;

/** One lifecycle owner around the existing physical watchdog for every individual adapter. */
public final class AnimalBrain {
  public static final String ARCHITECTURE = "UTILITY_ASSOCIATIVE_060";
  private final BiologicalDecisionState state;
  private ActionExecution execution;
  private UtilityEngine.Commitment commitment;
  private UtilityEngine.Commitment executing;
  private long lastPulse = Long.MIN_VALUE, lastIdlePulse = Long.MIN_VALUE;
  private boolean pulsing;
  public long pulses;

  public AnimalBrain(BiologicalDecisionState state) { this.state = state; }

  public void reset() {
    commitment = null;
    execution = null;
    lastPulse = lastIdlePulse = Long.MIN_VALUE;
  }

  public GoalExecution.Phase phase() {
    return execution == null ? GoalExecution.Phase.VALIDATE : execution.result().phase();
  }

  /** Inspector view only: a missing commitment has no invented lifecycle/action. */
  public Optional<ActionExecution.Result> execution() {
    return execution == null ? Optional.empty() : Optional.of(execution.result());
  }

  boolean failed(UtilityEngine.Commitment selected) {
    if (commitment != selected || execution == null) return false;
    var lifecycle = execution.result().state();
    return lifecycle == ActionExecution.State.FAILED || lifecycle == ActionExecution.State.ABORTED;
  }

  public String failure() { return execution == null ? "" : execution.result().reason(); }

  /** Multi-step body motors must stop when an earlier step yields ownership or completes. */
  public boolean motorActive() {
    return pulsing && commitment == state.commitment && commitment != null
        && (execution == null ? commitment.action().isEmpty()
            : execution.result().state() == ActionExecution.State.RUNNING
                && state.completedCommitId != commitment.id());
  }

  public boolean suspend(long now, String reason) {
    return execution != null && commitment == state.commitment && execution.suspend(now, reason);
  }

  public boolean resume(long now, BooleanSupplier stillValid) {
    return execution != null && commitment == state.commitment && execution.resume(now, stillValid);
  }

  public boolean abort(long now, String reason) {
    return execution != null && commitment == state.commitment && execution.abort(now, reason);
  }

  private boolean current(UtilityEngine.Commitment selected, ActionExecution active) {
    return state.commitment == selected && commitment == selected && execution == active;
  }

  UtilityEngine.Commitment outcomeSource(ActionOutcome outcome) {
    return executing != null && executing.action().equals(outcome.action())
        && executing.target().equals(outcome.target()) ? executing : state.commitment;
  }

  CompoundTag save() {
    var tag = new CompoundTag();
    if (execution == null || state.commitment != commitment) return tag;
    tag.putString("Action", commitment.action());
    tag.putString("Target", commitment.target().encoded());
    tag.putLong("Id", commitment.id());
    tag.putLong("Started", commitment.started());
    tag.putString("State", execution.result().state().name());
    tag.putString("Reason", execution.result().reason());
    tag.putLong("LastPulse", lastPulse);
    return tag;
  }

  void restore(CompoundTag tag, long now) {
    var selected = state.commitment;
    if (selected.action().isEmpty() || tag.isEmpty() || tag.getLong("Id") != selected.id()
        || tag.getLong("Started") != selected.started()
        || !tag.getString("Action").equals(selected.action())
        || !tag.getString("Target").equals(selected.target().encoded())) return;
    ActionExecution.State saved;
    try { saved = ActionExecution.State.valueOf(tag.getString("State")); }
    catch (IllegalArgumentException invalid) { return; }
    commitment = selected;
    execution = new ActionExecution(new ActionExecution.Identity(selected.action(), selected.target(),
        selected.id(), Math.min(now, Math.max(0, selected.started())), Long.MAX_VALUE));
    execution.ready(now);
    execution.start(now);
    execution.restore(saved, tag.getString("Reason"), now);
    lastPulse = tag.contains("LastPulse") ? Math.min(now, tag.getLong("LastPulse")) : Long.MIN_VALUE;
  }

  public GoalExecution.Status pulse(UUID id, long now, double distance, Supplier<String> guard,
      Runnable motor, BooleanSupplier finished, Consumer<String> recover) {
    if (pulsing) throw new IllegalStateException("Reentrant brain pulse");
    pulsing = true;
    executing = state.commitment;
    try {
      return pulseOnce(id, now, distance, guard, motor, finished, recover);
    } finally {
      pulsing = false;
      executing = null;
    }
  }

  private GoalExecution.Status pulseOnce(UUID id, long now, double distance, Supplier<String> guard,
      Runnable motor, BooleanSupplier finished, Consumer<String> recover) {
    var selected = state.commitment;
    if (selected != commitment) {
      commitment = selected;
      lastPulse = Long.MIN_VALUE;
      execution = selected.action().isEmpty() ? null : new ActionExecution(
          new ActionExecution.Identity(selected.action(), selected.target(), selected.id(),
              Math.min(now, Math.max(0, selected.started())), Long.MAX_VALUE));
      if (execution != null) {
        // No arbitrary lifetime replaces physical deadlines. Unbounded actions retain their
        // existing approach watchdog; the host must supply a real expiry for temporary goals.
        execution.ready(now);
        execution.start(now);
      }
    }
    if (selected.action().isEmpty()) {
      // Idle effectors still belong to the host, without inventing an IDLE objective.
      if (now != lastIdlePulse) {
        lastIdlePulse = now;
        motor.run();
      }
      return GoalExecution.Status.RUNNING;
    }
    var active = execution;
    if (state.completedCommitId == selected.id()) active.complete(now);
    var lifecycle = active.result().state();
    if (lifecycle == ActionExecution.State.COMPLETED) return GoalExecution.Status.SUCCESS;
    if (lifecycle == ActionExecution.State.FAILED || lifecycle == ActionExecution.State.ABORTED)
      return GoalExecution.Status.FAILURE;
    if (lifecycle == ActionExecution.State.SUSPENDED || now == lastPulse)
      return GoalExecution.Status.RUNNING;
    var before = state.lastOutcome;
    lastPulse = now;
    pulses++;
    var result = active.advance(now, distance,
        () -> {
          String verdict = guard.get();
          if (!current(selected, active)) active.abort(now, "Commitment replaced during validation");
          return verdict;
        }, motor,
        () -> {
          if (!current(selected, active)) {
            active.abort(now, "Commitment replaced during motor execution");
            return "";
          }
          var outcome = state.lastOutcome;
          if (outcome == before || outcome == null || !outcome.action().equals(selected.action())
              || !outcome.target().equals(selected.target())) return "";
          return switch (outcome.kind()) {
            case FAIL_ROUTE, FAIL_TARGET, STALE, FAIL_COST, FAIL_THREAT ->
                outcome.reason() == null || outcome.reason().isBlank()
                    ? outcome.kind().name() : outcome.reason();
            default -> "";
          };
        }, () -> current(selected, active)
            && (state.completedCommitId == selected.id() || finished.getAsBoolean()));
    if (!current(selected, active)) return GoalExecution.Status.RUNNING;
    if (result.state() == ActionExecution.State.FAILED) {
      if (state.lastOutcome == before)
        state.outcome(new ActionOutcome(selected.action(), selected.target(),
            result.reason().equals("APPROACH_STALLED") ? ActionOutcome.Kind.FAIL_ROUTE : ActionOutcome.Kind.FAIL_TARGET,
            Math.max(0, now - selected.started()), 0, 0, 0, result.reason()), now, id);
      recover.accept(result.reason());
      return GoalExecution.Status.FAILURE;
    }
    if (result.state() == ActionExecution.State.COMPLETED) {
      if (state.completedCommitId != selected.id())
        state.outcome(new ActionOutcome(selected.action(), selected.target(), ActionOutcome.Kind.SUCCESS,
            Math.max(0, now - selected.started()), 0, 0, 0, "verified body completion"), now, id, false);
      return GoalExecution.Status.SUCCESS;
    }
    return result.state() == ActionExecution.State.ABORTED
        ? GoalExecution.Status.FAILURE : GoalExecution.Status.RUNNING;
  }
}
