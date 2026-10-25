package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.identity.EcologyRegistry;

/** Immutable type definition. Negotiable influence never overrides a physical constraint. */
public record BrainProfile(String morphId, double consciousness, boolean provisional) {
  public BrainProfile {
    EcologyRegistry.validateId(morphId);
    if (!Double.isFinite(consciousness) || consciousness < 0 || consciousness > 1)
      throw new IllegalArgumentException("Consciousness must be finite and within [0,1]");
  }

  public InfluenceWeights weights() {
    return new InfluenceWeights(
        .65 - .45 * consciousness,
        .20 + .30 * consciousness,
        .15 + .15 * consciousness);
  }

  /** Relative influences in a common negotiated domain, not three raw scores to average. */
  public record InfluenceWeights(double instinctive, double deliberative, double subconscious) {}
}
