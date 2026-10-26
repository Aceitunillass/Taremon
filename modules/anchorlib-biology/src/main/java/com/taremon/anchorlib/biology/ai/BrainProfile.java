package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.identity.EcologyRegistry;

/** Immutable type definition. Negotiable influence never overrides a physical constraint. */
public record BrainProfile(String morphId, double consciousness, boolean provisional, MemoryMode memoryMode) {
  public enum MemoryMode { ASSOCIATIVE, CONTEXTUAL }

  public BrainProfile(String morphId, double consciousness, boolean provisional) {
    this(morphId, consciousness, provisional, MemoryMode.CONTEXTUAL);
  }

  public BrainProfile {
    java.util.Objects.requireNonNull(memoryMode);
    EcologyRegistry.validateId(morphId);
    if (!Double.isFinite(consciousness) || consciousness < 0 || consciousness > 1)
      throw new IllegalArgumentException("Consciousness must be finite and within [0,1]");
  }

  public InfluenceWeights weights() {
    return weights(InfluenceCurve.REFERENCE);
  }

  public InfluenceWeights weights(InfluenceCurve curve) { return curve.at(consciousness); }

  /** Relative influences in a common negotiated domain, not three raw scores to average. */
  public record InfluenceWeights(double instinctive, double deliberative, double subconscious) {
    public InfluenceWeights {
      if (!Double.isFinite(instinctive + deliberative + subconscious)
          || instinctive < 0 || deliberative < 0 || subconscious < 0
          || Math.abs(instinctive + deliberative + subconscious - 1) > 1e-12)
        throw new IllegalArgumentException("Influence weights must be nonnegative and sum to one");
    }
  }

  /** Configured once by the host, independently of the fixed per-type C value. */
  public record InfluenceCurve(InfluenceWeights atZero, InfluenceWeights atOne) {
    public static final InfluenceCurve REFERENCE = new InfluenceCurve(
        new InfluenceWeights(.65,.20,.15), new InfluenceWeights(.20,.50,.30));
    public InfluenceCurve {
      java.util.Objects.requireNonNull(atZero);
      java.util.Objects.requireNonNull(atOne);
      if (!(atZero.subconscious() > 0)
          || Math.abs(atOne.subconscious() - 2 * atZero.subconscious()) > 1e-12
          || atOne.instinctive() > atZero.instinctive()
          || atOne.deliberative() < atZero.deliberative())
        throw new IllegalArgumentException("Curve must retain basic learning and canonical integration/doubling");
    }
    public InfluenceWeights at(double c) {
      if (!Double.isFinite(c) || c < 0 || c > 1)
        throw new IllegalArgumentException("Consciousness must be within [0,1]");
      return new InfluenceWeights(
          atZero.instinctive() + (atOne.instinctive() - atZero.instinctive()) * c,
          atZero.deliberative() + (atOne.deliberative() - atZero.deliberative()) * c,
          atZero.subconscious() + (atOne.subconscious() - atZero.subconscious()) * c);
    }
  }
}
