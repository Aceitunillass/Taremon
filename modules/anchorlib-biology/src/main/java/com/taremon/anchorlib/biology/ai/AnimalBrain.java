package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.function.*;

/**
 * One execution and outcome contract for every animal adapter. Body tasks may run asynchronously.
 */
public final class AnimalBrain {
  public static final String ARCHITECTURE = "UTILITY_ASSOCIATIVE_060";
  private final BiologicalDecisionState state;
  private GoalExecution execution = new GoalExecution();
  private UtilityEngine.Commitment commitment;
  public long pulses;

  public AnimalBrain(BiologicalDecisionState state) {
    this.state = state;
  }

  public void reset() {
    commitment = null;
    execution = new GoalExecution();
  }

  public GoalExecution.Phase phase() {
    return execution.phase();
  }

  boolean failed(UtilityEngine.Commitment selected) {
    return commitment == selected && execution.phase() == GoalExecution.Phase.FAILED;
  }

  public String failure() {
    return execution.failure();
  }

  public GoalExecution.Status pulse(
      UUID id,
      long now,
      double distance,
      Supplier<String> guard,
      Runnable motor,
      BooleanSupplier finished,
      Consumer<String> recover) {
    var selected = state.commitment;
    if (selected != commitment) {
      execution = new GoalExecution();
      commitment = selected;
    }
    var before = state.lastOutcome;
    if (selected.action().isEmpty()) {
      motor.run();
      return GoalExecution.Status.RUNNING;
    }
    // Completion is terminal for this commitment. A newly selected commitment gets a fresh tree.
    if (state.completedCommitId == selected.id()) {
      execution.complete();
      return GoalExecution.Status.SUCCESS;
    }
    // Failure is terminal for this commitment, like completion. Re-deliberation may
    // select a fresh commitment; repeated pulses must not retrain or extend its cooldown.
    if (execution.phase() == GoalExecution.Phase.FAILED) return GoalExecution.Status.FAILURE;
    pulses++;
    var status =
        execution.tick(
            selected.action(),
            selected.target().encoded(),
            now,
            distance,
            guard,
            motor,
            () -> {
              var result = state.lastOutcome;
              if (result == before
                  || result == null
                  || !result.action().equals(selected.action())
                  || !result.target().equals(selected.target())) return "";
              return switch (result.kind()) {
                case FAIL_ROUTE, FAIL_TARGET, STALE, FAIL_COST, FAIL_THREAT ->
                    result.reason() == null || result.reason().isBlank()
                        ? result.kind().name()
                        : result.reason();
                default -> "";
              };
            },
            () -> state.completedCommitId == selected.id() || finished.getAsBoolean());
    // A body may replace its goal while executing. Never punish or complete the replacement.
    if (!state.commitment.equals(selected)) return status;
    if (status == GoalExecution.Status.FAILURE) {
      if (state.lastOutcome == before)
        state.outcome(
            new ActionOutcome(
                selected.action(),
                selected.target(),
                execution.failure().equals("APPROACH_STALLED")
                    ? ActionOutcome.Kind.FAIL_ROUTE
                    : ActionOutcome.Kind.FAIL_TARGET,
                Math.max(0, now - selected.started()),
                0,
                0,
                0,
                execution.failure()),
            now,
            id);
      recover.accept(execution.failure());
    } else if (status == GoalExecution.Status.SUCCESS && state.completedCommitId != selected.id()) {
      state.outcome(
          new ActionOutcome(
              selected.action(),
              selected.target(),
              ActionOutcome.Kind.SUCCESS,
              Math.max(0, now - selected.started()),
              0,
              0,
              0,
              "verified body completion"),
          now,
          id,
          false);
    }
    return status;
  }
}
