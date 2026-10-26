package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.TargetKey;
import java.util.*;
import java.util.function.*;

/** Explicit lifecycle around the existing physical watchdog. One instance per commitment. */
public final class ActionExecution {
  public enum State { PROPOSED, READY, RUNNING, SUSPENDED, COMPLETED, FAILED, ABORTED }
  public record Identity(String action, TargetKey target, long commitmentId, long proposedAt, long expiresAt) {
    public Identity {
      Objects.requireNonNull(action);
      Objects.requireNonNull(target);
      if (action.isBlank() || commitmentId < 0 || proposedAt < 0 || expiresAt <= proposedAt)
        throw new IllegalArgumentException("Invalid action identity or lifetime");
    }
  }
  public record Result(State state, GoalExecution.Phase phase, String reason) {}

  private final Identity identity;
  private final GoalExecution motor = new GoalExecution();
  private State state = State.PROPOSED;
  private String reason = "";
  private long lastTime, lastMotorTime = -1, suspendedAt, suspendedTicks;
  private boolean advancing;
  private boolean validating;
  private Result snapshot;

  public ActionExecution(Identity identity) {
    this.identity = Objects.requireNonNull(identity);
    lastTime = identity.proposedAt();
  }

  public Identity identity() { return identity; }
  public Result result() {
    var phase = motor.phase();
    if (snapshot == null || snapshot.state() != state || snapshot.phase() != phase
        || !snapshot.reason().equals(reason)) snapshot = new Result(state, phase, reason);
    return snapshot;
  }

  public boolean ready(long now) {
    if (!check(now) || state != State.PROPOSED) return false;
    state = State.READY;
    return true;
  }

  public boolean start(long now) {
    if (!check(now) || state != State.READY) return false;
    state = State.RUNNING;
    return true;
  }

  /** An already observed completion can arrive from a coordinated body/contact event. */
  boolean complete(long now) {
    if (!check(now) || state == State.PROPOSED) return false;
    motor.complete();
    state = State.COMPLETED;
    reason = "";
    return true;
  }

  /** Restore only outcome evidence, never a world callback or an unchecked paused route. */
  void restore(State saved, String savedReason, long now) {
    if (saved == State.COMPLETED) complete(now);
    else if (saved == State.FAILED && check(now)) {
      reason = savedReason.isBlank() ? "Persisted execution failure" : savedReason;
      motor.restoreFailure(reason);
      state = State.FAILED;
    } else if (saved == State.SUSPENDED || saved == State.ABORTED)
      abort(now, saved == State.SUSPENDED
          ? "Suspended objective requires fresh selection after reload" : savedReason);
  }

  public boolean suspend(long now, String why) {
    Objects.requireNonNull(why);
    if (!check(now) || state != State.RUNNING) return false;
    state = State.SUSPENDED;
    suspendedAt = now;
    reason = why;
    return true;
  }

  /** A fresh physical/target check is mandatory; a lost target aborts this old commitment. */
  public boolean resume(long now, BooleanSupplier stillValid) {
    if (validating) throw new IllegalStateException("Reentrant objective validation");
    if (!check(now) || state != State.SUSPENDED) return false;
    validating = true;
    try {
      boolean valid = stillValid.getAsBoolean();
      if (state != State.SUSPENDED) return false;
      if (!valid) {
        state = State.ABORTED;
        reason = "Suspended objective is no longer valid";
        return false;
      }
      suspendedTicks += now - suspendedAt;
      state = State.RUNNING;
      reason = "";
      return true;
    } catch (RuntimeException | Error failure) {
      if (state == State.SUSPENDED) {
        state = State.FAILED;
        reason = "Objective validation exception: " + failure.getClass().getSimpleName();
      }
      throw failure;
    } finally {
      validating = false;
    }
  }

  public boolean abort(long now, String why) {
    Objects.requireNonNull(why);
    if (!check(now)) return false;
    state = State.ABORTED;
    reason = why;
    return true;
  }

  public Result advance(long now, double distance, Supplier<String> guard, Runnable step,
      Supplier<String> motorFailure, BooleanSupplier finished) {
    if (advancing) throw new IllegalStateException("Reentrant action execution");
    if (!check(now) || state != State.RUNNING || now == lastMotorTime) return result();
    lastMotorTime = now;
    advancing = true;
    try {
      var outcome = motor.tick(identity.action(), identity.target().encoded(), now - suspendedTicks,
          distance, () -> {
            String verdict = guard.get();
            return state == State.RUNNING ? verdict : "LIFECYCLE_CHANGED";
          }, step,
          () -> state == State.RUNNING ? motorFailure.get() : "",
          () -> state == State.RUNNING && finished.getAsBoolean());
      // A motor can synchronously suspend/abort itself. Do not overwrite that transition.
      if (state == State.RUNNING) {
        if (outcome == GoalExecution.Status.SUCCESS) state = State.COMPLETED;
        else if (outcome == GoalExecution.Status.FAILURE) {
          state = State.FAILED;
          reason = motor.failure();
        }
      }
      return result();
    } catch (RuntimeException | Error failure) {
      if (state == State.RUNNING) {
        state = State.FAILED;
        reason = "Executor exception: " + failure.getClass().getSimpleName();
      }
      throw failure;
    } finally {
      advancing = false;
    }
  }

  private boolean check(long now) {
    if (now < lastTime) throw new IllegalArgumentException("Simulation time moved backwards");
    lastTime = now;
    if (terminal()) return false;
    if (now >= identity.expiresAt()) {
      state = State.ABORTED;
      reason = "Objective expired";
      return false;
    }
    return true;
  }

  private boolean terminal() {
    return state == State.COMPLETED || state == State.FAILED || state == State.ABORTED;
  }
}
