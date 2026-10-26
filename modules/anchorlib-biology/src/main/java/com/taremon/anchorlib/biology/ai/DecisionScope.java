package com.taremon.anchorlib.biology.ai;

import java.util.Objects;
import java.util.UUID;

/** Host-owned, read-only scope and physical assessment for one synchronous decision. */
public record DecisionScope(UUID anchorId, String dimensionId, long environmentRevision,
    BrainProfile profile, InstinctSignals physiology) {
  public DecisionScope {
    Objects.requireNonNull(dimensionId);
    Objects.requireNonNull(profile);
    Objects.requireNonNull(physiology);
    if (dimensionId.isBlank() || environmentRevision < 0)
      throw new IllegalArgumentException("Missing decision scope or invalid environment revision");
  }
}
