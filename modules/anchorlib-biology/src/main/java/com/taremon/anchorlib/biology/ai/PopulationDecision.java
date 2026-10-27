package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.DecisionBudget;
import com.taremon.anchorlib.biology.genetics.PopulationGenetics;
import java.util.*;

/** One scoped three-system decision for a bounded, real population, never one agent per particle. */
public final class PopulationDecision {
  private PopulationDecision() {}

  public static NormalizedUtility.Decision decide(DecisionContext.BiologicalInputs inputs,
      DecisionScope scope, BiologicalDecisionState state,
      List<PopulationGenetics.Cohort> cohorts, List<NormalizedUtility.Candidate> supplied) {
    if (supplied.size() > DecisionBudget.MAX_PROPOSALS)
      throw new IllegalArgumentException("Population proposal budget exceeded");
    var values = new CohortDecisionValues(cohorts);
    var candidates = new ArrayList<NormalizedUtility.Candidate>(supplied.size());
    for (var c : supplied) candidates.add(CapabilityRequirements.apply(c, inputs.capabilities()));
    boolean foodHere = LifeGoalRisk.foodAvailable(candidates);
    candidates.replaceAll(c -> LifeGoalRisk.adapt(c, inputs, foodHere));
    state.adaptation.scope(scope.anchorId(), scope.dimensionId());
    state.adaptation.memoryMode(scope.profile().memoryMode());
    state.adaptation.observe(inputs.biology(), state.commitment, values.plasticity());
    state.decisions++;
    var decision = TribrainDecision.decide(inputs, scope, state, candidates, values);
    for (var e : decision.evaluations()) e.diagnostics().addProperty("actualCohorts", cohorts.size());
    return ActionContinuation.apply(state, inputs.biology(), decision);
  }
}
