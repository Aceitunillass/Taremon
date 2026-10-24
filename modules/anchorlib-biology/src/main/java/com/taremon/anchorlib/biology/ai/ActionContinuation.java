package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;

/** Core hysteresis owns the bounded motor commitment. No indefinite second veto on deliberation. */
public final class ActionContinuation {
  private ActionContinuation() {}

  public static NormalizedUtility.Decision apply(
      BiologicalOrganism organism, NormalizedUtility.Decision proposed) {
    var state = organism.decisionState();
    state.continuationHealth = organism.healthScore();
    state.continuationPhase =
        proposed.chosen() == null ? "" : proposed.chosen().candidate().circadianPhase();
    if (proposed.chosen() != null) {
      proposed.chosen().trace().addProperty("continuationLocked", false);
      proposed
          .chosen()
          .trace()
          .addProperty("continuationPolicy", "bounded genetic hysteresis; reassess every decision");
    }
    return proposed;
  }
}
