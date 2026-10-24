package com.taremon.anchorlib.ai;

public record ActionOutcome(
    String action,
    TargetKey target,
    Kind kind,
    long duration,
    double energySpent,
    double benefitReceived,
    double damageReceived,
    String reason) {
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
