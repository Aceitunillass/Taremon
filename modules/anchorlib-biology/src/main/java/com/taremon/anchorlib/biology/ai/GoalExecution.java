package com.taremon.anchorlib.biology.ai;

import java.util.function.*;

/**
 * Three-leaf reactive behavior sequence: guard, motor task, verify. Species own the effectors. A
 * running leaf is revisited on the next scheduled pulse. Urgent Utility interrupts can always
 * replace the plan. No tree search, per-frame allocations, or global state.
 */
public final class GoalExecution {
  public enum Status {
    RUNNING,
    SUCCESS,
    FAILURE
  }

  public enum Phase {
    VALIDATE,
    APPROACH,
    HANDLE,
    VERIFY,
    COMPLETE,
    FAILED
  }

  private String action = "", target = "", failure = "";
  private long lastProgress, lastPulse = Long.MIN_VALUE;
  private double bestDistance = Double.POSITIVE_INFINITY;
  private Phase phase = Phase.VALIDATE;

  public Status tick(
      String action,
      String target,
      long now,
      double distance,
      Supplier<String> guard,
      Runnable motor,
      BooleanSupplier finished) {
    return tick(action, target, now, distance, guard, motor, () -> "", finished);
  }

  public Status tick(
      String action,
      String target,
      long now,
      double distance,
      Supplier<String> guard,
      Runnable motor,
      Supplier<String> motorFailure,
      BooleanSupplier finished) {
    if (!this.action.equals(action) || !this.target.equals(target) || now < lastPulse) {
      this.action = action;
      this.target = target;
      lastProgress = now;
      bestDistance = Double.POSITIVE_INFINITY;
      failure = "";
    }
    lastPulse = now;
    failure = "";
    phase = Phase.VALIDATE;
    String reason = guard.get();
    if (!reason.equals("READY")) return fail(reason);
    if (Double.isNaN(distance) || distance < 0) return fail("INVALID_DISTANCE");
    if (distance > .25) {
      if (distance < bestDistance - .02) {
        bestDistance = distance;
        lastProgress = now;
      } else if (now - lastProgress >= 200) return fail("APPROACH_STALLED");
      phase = Phase.APPROACH;
    } else {
      bestDistance = Double.POSITIVE_INFINITY;
      lastProgress = now;
      phase = Phase.HANDLE;
    }
    motor.run();
    String motorRejection = motorFailure.get();
    if (!motorRejection.isEmpty()) return fail(motorRejection);
    Phase executing = phase;
    phase = Phase.VERIFY;
    if (finished.getAsBoolean()) {
      phase = Phase.COMPLETE;
      return Status.SUCCESS;
    }
    // Verification remains RUNNING until the effector reports completion, never on an animation.
    phase = executing;
    return Status.RUNNING;
  }

  private Status fail(String reason) {
    failure = reason;
    phase = Phase.FAILED;
    return Status.FAILURE;
  }

  void complete() {
    failure = "";
    phase = Phase.COMPLETE;
  }

  void restoreFailure(String reason) {
    fail(reason);
  }

  public Phase phase() {
    return phase;
  }

  public String failure() {
    return failure;
  }
}
