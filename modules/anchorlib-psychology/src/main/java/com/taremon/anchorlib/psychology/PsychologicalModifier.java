package com.taremon.anchorlib.psychology;

public record PsychologicalModifier(double utilityDelta, String reason) {
  public PsychologicalModifier {
    utilityDelta = Double.isFinite(utilityDelta) ? Math.max(-.15, Math.min(.15, utilityDelta)) : 0;
    reason = reason == null ? "" : reason;
  }
}
