package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import java.util.function.ToDoubleFunction;

/** Value calculations over real cohort fractions. Never averages or synthesizes a genome. */
final class CohortDecisionValues {
  private final List<PopulationGenetics.Cohort> cohorts;
  final UtilityEngine.Policy policy;

  CohortDecisionValues(List<PopulationGenetics.Cohort> cohorts) {
    this.cohorts = List.copyOf(cohorts);
    double total = this.cohorts.stream().mapToDouble(PopulationGenetics.Cohort::fraction).sum();
    if (cohorts.isEmpty() || cohorts.size() > PopulationGenetics.MAX_COHORTS
        || !Double.isFinite(total) || Math.abs(total - 1) > 1e-9
        || cohorts.stream().anyMatch(c -> !Double.isFinite(c.fraction()) || c.fraction() < 0))
      throw new IllegalArgumentException("Expected normalized actual population cohorts");
    policy = new UtilityEngine.Policy(mean(GeneticProfile::startThreshold),
        mean(GeneticProfile::abortThreshold), Math.round(mean(GeneticProfile::minimumCommitTicks)),
        mean(GeneticProfile::switchMargin), mean(GeneticProfile::targetSwitchMargin));
  }

  private double mean(ToDoubleFunction<GeneticProfile> value) {
    return cohorts.stream().mapToDouble(c -> c.fraction() * value.applyAsDouble(c.profile())).sum();
  }

  double plasticity() { return mean(GeneticProfile::plasticity); }

  double preview(NormalizedUtility.Candidate candidate) {
    return mean(g -> NormalizedUtility.preview(candidate, g));
  }

  NormalizedUtility.Evaluation evaluate(NormalizedUtility.Candidate candidate,
      boolean same, boolean crisis, long now, long age) {
    double score = 0, benefit = 0, cost = 0, risk = 0;
    for (var cohort : cohorts) {
      var e = NormalizedUtility.evaluate(candidate, cohort.profile(), same, crisis, null, now, age);
      double f = cohort.fraction();
      score += f * e.score(); benefit += f * e.expectedBenefit();
      cost += f * e.perceivedCost(); risk += f * e.perceivedRisk();
    }
    double threshold = same ? policy.abortThreshold() : policy.startThreshold();
    return new NormalizedUtility.Evaluation(candidate, score, threshold,
        candidate.allowed() && score >= threshold, candidate.allowed() ? "" : candidate.gate(),
        benefit, cost, risk, policy.startThreshold(), policy.abortThreshold());
  }

  double learnedRiskDelta(NormalizedUtility.Candidate candidate, double learnedRisk,
      boolean same, boolean crisis, long now, long age) {
    // Score each nonlinear cost/risk combination before weighting, as for biological values.
    return mean(g -> {
      var e = NormalizedUtility.evaluate(candidate, g, same, crisis, null, now, age);
      double risk = UtilityEngine.unit((candidate.risk() + learnedRisk) * (1.25 - .50 * g.riskTolerance()));
      var p = new UtilityEngine.ActionProposal(candidate.action(),
          com.taremon.anchorlib.ai.TargetKey.parse(candidate.target()), candidate.category(),
          e.expectedBenefit(), e.perceivedCost(), risk, candidate.distance(), candidate.handling(),
          candidate.switching(), candidate.profile(), candidate.allowed(), candidate.gate(), false);
      return UtilityEngine.score(p) - e.score();
    });
  }
}
