package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import java.util.*;

final class BrainContractFixtures {
  static final UUID ID = new UUID(1, 2), ANCHOR = new UUID(3, 4);
  static final UtilityEngine.Policy POLICY = new UtilityEngine.Policy(.2, .1, 50, .075, .045);
  static DecisionContext context(double consciousness) {
    return context(consciousness, UtilityEngine.Commitment.empty());
  }
  static DecisionContext context(double consciousness, UtilityEngine.Commitment commitment) {
    var snapshot = new BiologicalSnapshot(ID, 100, .4, .8, .6, .9, .2, .7, "ADULT", .5,
        GeneticProfile.of(Genome17.baseline()), commitment.action(), commitment.target(),
        100 - commitment.started(), "AQUATIC", "", "");
    var learning = new LearningFrame(commitment.action(), .4, .8, .9, .6, .2, .7,
        false, "", 100, true);
    return new DecisionContext(ANCHOR, "test:sea", new DecisionContext.Versions(1, 2, 3),
        new BrainProfile("test:animal", consciousness, true), snapshot, new CreatureCapabilities(0),
        new DecisionContext.Habitat(.7, true, "", Map.of("oxygen", .8)), learning, DecisionContext.Observations.EMPTY, commitment);
  }
  static DecisionContext observed(DecisionContext c, DecisionContext.Observations observations) {
    return new DecisionContext(c.anchorId(),c.dimensionId(),c.versions(),c.profile(),c.biology(),
        c.capabilities(),c.habitat(),c.learning(),observations,c.commitment());
  }
  static UtilityEngine.ActionProposal action(String name, boolean allowed, boolean interrupt) {
    return new UtilityEngine.ActionProposal(name, TargetKey.parse("cell:12"), "NEGOTIABLE",
        .8, .1, .2, .1, 0, 0, UtilityEngine.Profile.GENERAL, allowed,
        allowed ? "" : "No physical route", interrupt);
  }
  static ActionArbiter.Proposal proposal(String name, double value, double memory) {
    return new ActionArbiter.Proposal(action(name, true, false), value, value, memory);
  }
  static InstinctSignals.Signal signal(InstinctSignals.Hazard hazard, InstinctSignals.Urgency urgency,
      double risk, double ticks, String... actions) {
    return new InstinctSignals.Signal(hazard, urgency, risk, ticks, Set.of(actions), "measured physical budget");
  }
  private BrainContractFixtures() {}
}
