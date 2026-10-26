package com.taremon.anchorlib.ai;

public record ActionOutcome(
    String action,
    TargetKey target,
    Kind kind,
    long duration,
    double energySpent,
    double benefitReceived,
    double damageReceived,
    String reason,
    java.util.UUID evidenceId) {
  /** Each physical observation has an identity. Re-delivery must retain that identity. */
  public ActionOutcome(String action, TargetKey target, Kind kind, long duration,
      double energySpent, double benefitReceived, double damageReceived, String reason) {
    this(action, target, kind, duration, energySpent, benefitReceived, damageReceived, reason,
        java.util.UUID.randomUUID());
  }

  public ActionOutcome {
    java.util.Objects.requireNonNull(evidenceId);
  }
  public enum Kind {
    SUCCESS,
    PARTIAL_SUCCESS,
    FAIL_TARGET,
    FAIL_ROUTE,
    FAIL_COST,
    FAIL_THREAT,
    CANCEL_HARD_INTERRUPT,
    CANCEL_LIFECYCLE,
    STALE
  }
}
