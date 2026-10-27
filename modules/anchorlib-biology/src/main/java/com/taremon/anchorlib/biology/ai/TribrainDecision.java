package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import java.util.*;

/** Adapts existing proposals and learned predictions to the one live three-system arbiter.
 * No second selection, learning store, world sensor or motor runs here. */
final class TribrainDecision {
  private TribrainDecision() {}

  static NormalizedUtility.Decision decide(DecisionContext.BiologicalInputs inputs,
      DecisionScope scope, BiologicalDecisionState state, List<NormalizedUtility.Candidate> candidates) {
    return decide(inputs, scope, state, candidates, null);
  }

  static NormalizedUtility.Decision decide(DecisionContext.BiologicalInputs inputs,
      DecisionScope scope, BiologicalDecisionState state, List<NormalizedUtility.Candidate> candidates,
      CohortDecisionValues population) {
    var snapshot = inputs.biology();
    var g = snapshot.genome();
    var policy = population == null
        ? new UtilityEngine.Policy(g.startThreshold(), g.abortThreshold(),
            g.minimumCommitTicks(), g.switchMargin(), g.targetSwitchMargin()) : population.policy;
    var current = state.commitment;
    long now = snapshot.simulationTime();
    long captureRevision = state.decisions;
    boolean crisis = candidates.stream().filter(NormalizedUtility.Candidate::allowed)
        .filter(c -> c.urgency() >= .8 && !c.ambient()).map(NormalizedUtility.Candidate::need)
        .distinct().count() >= 2;
    var oldValues = new ArrayList<NormalizedUtility.Evaluation>();
    var proposals = new ArrayList<ActionArbiter.Proposal>();
    var memories = new ArrayList<DecisionContext.MemoryCue>();
    var actionableUrgencies = scope.physiology().signals().stream()
        .filter(s -> s.urgency() == InstinctSignals.Urgency.URGENT)
        .filter(s -> candidates.stream().anyMatch(c -> c.allowed()
            && !state.failures.blocked(TargetKey.parse(c.target()), now) && responds(s, c)))
        .toList();
    for (var original : candidates) {
      var key = TargetKey.parse(original.target());
      var c = state.failures.blocked(key, now) ? original.gate(false, "target failure cooldown") : original;
      boolean same = current.action().equals(c.action()) && current.target().equals(key);
      if (!current.action().isEmpty() && !same) c = c.switching(Math.max(c.switching(), 1));
      // The genetic/cost model is reused as a value calculation, never as a selector.
      // id=null deliberately excludes learned risk, utility and jitter from these two values.
      long age = same ? Math.max(0, now - current.started()) : 0;
      var deliberative = population == null
          ? NormalizedUtility.evaluate(c, g, same, crisis, null, now, age)
          : population.evaluate(c, same, crisis, now, age);
      double i = population == null ? NormalizedUtility.preview(c, g) : population.preview(c);
      double unattended = 1;
      boolean urgentRelief = false;
      for (var signal : actionableUrgencies) {
        if (responds(signal, c)) urgentRelief = true;
        else unattended *= 1 - signal.objectiveRisk();
      }
      // Value the cost of leaving an urgent, addressable need unattended only in instinct.
      // Deliberation and memory still negotiate the choice; this is not a hard priority.
      i = (urgentRelief ? 1 : i) * unattended;
      var action = new UtilityEngine.ActionProposal(c.action(), key, c.category(),
          deliberative.expectedBenefit(), deliberative.perceivedCost(), deliberative.perceivedRisk(),
          c.distance(), c.handling(), c.switching(), c.profile(), c.allowed(), c.gate(), false);
      proposals.add(new ActionArbiter.Proposal(action, i, deliberative.score(), 0));
      oldValues.add(deliberative);

      double psych = 0, learnedRisk = 0, adaptive = 0, novelty = 0, jitter = 0;
      if (c.allowed()) {
        // One bounded read of each existing learning source, before the pure pipeline runs.
        learnedRisk = BiologyExtensions.risk(snapshot.organismId(), c.action(), c.target(), now);
        psych = BiologyExtensions.utility(snapshot.organismId(), c.action(), c.target(), now);
        double cap = c.ambient() ? .30 : .25;
        psych = Math.max(-cap, Math.min(cap, psych));
        if (psych > 0) psych = Math.min(psych, cap * c.urgency());
        if (!c.ambient() && c.urgency() < .05) psych = Math.min(0, psych);
        adaptive = state.adaptation.modifier(c.action(), key, snapshot, c.urgency());
        if (c.action().equals("INVESTIGATE") && key instanceof TargetKey.EntityTarget entity) {
          double retained = state.habituation.novelty(entity.id(), now);
          var habituated = c.urgency(c.urgency() * retained);
          novelty = (population == null
              ? NormalizedUtility.evaluate(habituated, g, same, crisis, null, now, 0)
              : population.evaluate(habituated, same, crisis, now, 0)).score() - deliberative.score();
        }
        if (c.ambient()) jitter = UtilityEngine.ambientJitter(snapshot.organismId(), now, c.action(), key);
      }
      double predictedRisk = UtilityEngine.unit((c.risk() + learnedRisk) * (1.25 - .50 * g.riskTolerance()));
      var riskAdjusted = new UtilityEngine.ActionProposal(action.action(), key, action.category(),
          action.expectedBenefit(), action.perceivedCost(), predictedRisk, action.distance(),
          action.handling(), action.switching(), action.profile(), action.allowed(), action.gate(), false);
      double riskDelta = population == null ? UtilityEngine.score(riskAdjusted) - deliberative.score()
          : population.learnedRiskDelta(c, learnedRisk, same, crisis, now, age);
      double modulation = signed(psych + adaptive + novelty + jitter + riskDelta);
      // This is a captured prediction for an already-proposed action, not a new persistent memory.
      memories.add(new DecisionContext.MemoryCue(c.action(), key, modulation, 1, now));
      final double[] modulationTrace = {psych, learnedRisk, riskDelta, adaptive, novelty, jitter};
      deliberative.diagnostics().decorate(trace -> {
        trace.addProperty("psychDelta", modulationTrace[0]);
        trace.addProperty("learnedRisk", modulationTrace[1]);
        trace.addProperty("learnedRiskDelta", modulationTrace[2]);
        trace.addProperty("adaptiveDelta", modulationTrace[3]);
        trace.addProperty("habituationDelta", modulationTrace[4]);
        trace.addProperty("ambientJitter", modulationTrace[5]);
      });
    }
    // Perception/memory revisions identify this acquisition, not a fictitious global cache version.
    // The context is consumed synchronously here and is never reused in a later decision.
    var context = new DecisionContext(scope.anchorId(), scope.dimensionId(),
        new DecisionContext.Versions(scope.environmentRevision(), captureRevision, captureRevision),
        scope.profile(), snapshot, inputs.capabilities(), inputs.habitat(), inputs.learning(),
        new DecisionContext.Observations(scope.physiology(), List.of(), Map.of(), memories), current);
    var byProposal = new IdentityHashMap<ActionArbiter.Proposal, Integer>();
    for (int n = 0; n < proposals.size(); n++)
      byProposal.put(proposals.get(n), n);
    var pipeline = new BrainPipeline(BrainPipeline.InstinctController.PHYSIOLOGICAL,
        (sample, signals) -> List.copyOf(proposals),
        (sample, signals, p) -> sample.observations().memories().get(byProposal.get(p)).predictedValue());
    var resolution = pipeline.decide(context, policy);
    var result = new ArrayList<NormalizedUtility.Evaluation>();
    NormalizedUtility.Evaluation chosen = null;
    var weights = scope.profile().weights();
    for (int n = 0; n < oldValues.size(); n++) {
      var previous = oldValues.get(n);
      var scored = resolution.evaluations().get(n);
      var candidate = previous.candidate().gate(scored.proposal().allowed(), scored.proposal().gate())
          .interrupt(scored.proposal().hardInterrupt());
      var trace = previous.diagnostics();
      var proposal = proposals.get(n);
      var memory = memories.get(n);
      double threshold = current.matches(scored.proposal()) ? policy.abortThreshold() : policy.startThreshold();
      trace.decorate(json -> {

        json.addProperty("selectionAuthority", "BrainPipeline/ActionArbiter");
        json.addProperty("dimension", scope.dimensionId());
        json.addProperty("environmentRevision", scope.environmentRevision());
        json.addProperty("captureRevision", captureRevision);
        json.addProperty("simulationTime", now);
        json.addProperty("consciousness", scope.profile().consciousness());
        json.addProperty("instinctiveWeight", weights.instinctive());
        json.addProperty("deliberativeWeight", weights.deliberative());
        json.addProperty("subconsciousWeight", weights.subconscious());
        json.addProperty("instinctiveValue", proposal.instinctiveValue());
        json.addProperty("deliberativeValue", proposal.deliberativeValue());
        json.addProperty("subconsciousValue", memory.predictedValue());
        json.addProperty("baseBiologicalScore", scored.baseScore());
        json.addProperty("finalScore", scored.score());
        json.addProperty("score", scored.score());
        json.addProperty("allowed", candidate.allowed());
        json.addProperty("gate", candidate.gate());
        json.addProperty("hardInterrupt", candidate.hardInterrupt());
        json.addProperty("eligible", scored.eligible());
        json.addProperty("emergency", resolution.emergency().map(s -> s.hazard().name()).orElse(""));
        json.addProperty("threshold", threshold);
        json.addProperty("thresholdBypassed", candidate.hardInterrupt() && scored.eligible() && scored.score() < threshold);
      });
      var evaluation = new NormalizedUtility.Evaluation(candidate, scored.score(), threshold,
          scored.eligible(), scored.rejection(), previous.expectedBenefit(), previous.perceivedCost(),
          previous.perceivedRisk(), policy.startThreshold(), policy.abortThreshold(), trace,
          new NormalizedUtility.ScoreDetails(scored.baseScore(), scored.score() - scored.baseScore(), 0));
      result.add(evaluation);
      if (scored == resolution.selection().chosen()) {
        chosen = evaluation;
        trace.addProperty("selectionReason", resolution.reason());
      }
    }
    return new NormalizedUtility.Decision(chosen, List.copyOf(result), resolution.emergency().orElse(null));
  }

  private static double signed(double value) {
    return Double.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0;
  }

  private static boolean responds(InstinctSignals.Signal signal, NormalizedUtility.Candidate candidate) {
    return signal.hazard() == InstinctSignals.Hazard.NUTRITION
        ? LifeGoalRisk.nutritionResponse(candidate)
        : signal.responseActions().contains(candidate.action());
  }
}

