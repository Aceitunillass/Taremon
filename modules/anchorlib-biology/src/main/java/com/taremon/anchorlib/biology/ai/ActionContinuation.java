package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;

/** Core hysteresis owns the bounded motor commitment. No indefinite second veto on deliberation. */
public final class ActionContinuation {
  private ActionContinuation() {}

  public static NormalizedUtility.Decision apply(
      BiologicalOrganism organism, NormalizedUtility.Decision proposed) {
    return apply(organism.decisionState(), organism.healthScore(), proposed);
  }

  public static NormalizedUtility.Decision apply(
      BiologicalDecisionState state, BiologicalSnapshot snapshot, NormalizedUtility.Decision proposed) {
    return apply(state, snapshot.health(), proposed);
  }

  private static NormalizedUtility.Decision apply(
      BiologicalDecisionState state, double health, NormalizedUtility.Decision proposed) {
    state.continuationHealth = health;
    state.continuationPhase =
        proposed.chosen() == null ? "" : proposed.chosen().candidate().circadianPhase();
    if (proposed.chosen() != null) {
      proposed.chosen().diagnostics().addProperty("continuationLocked", false);
      proposed
          .chosen()
          .diagnostics()
          .addProperty("continuationPolicy", "bounded genetic hysteresis; reassess every decision");
    }
    return proposed;
  }
}
