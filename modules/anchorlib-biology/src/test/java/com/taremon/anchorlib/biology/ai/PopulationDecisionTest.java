package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PopulationDecisionTest {
  private final List<PopulationGenetics.Cohort> cohorts = List.of(
      new PopulationGenetics.Cohort(Genome17.legacy(12), .25),
      new PopulationGenetics.Cohort(Genome17.legacy(98), .75));

  private NormalizedUtility.Candidate candidate(String action, double risk) {
    return new NormalizedUtility.Candidate(action, "cell:3", Genome17.Primary.RESOURCE,
        .95, .9, .07, risk, .1, .05, 0, true, "real resource");
  }

  private DecisionScope scope(DecisionCaptureIntegrationTest.Organism o, InstinctSignals signals) {
    return new DecisionScope(o.anchorId(), "fixture:sea", 7,
        new BrainProfile(o.morph().id(), .5, true, BrainProfile.MemoryMode.ASSOCIATIVE), signals);
  }

  @Test void usesActualCohortValuesAndThresholdsWithoutMutatingPopulation() {
    var o = new DecisionCaptureIntegrationTest.Organism();
    var inputs = o.decisionInputs(); var c = candidate("PHOTOSYNTHESIZE", .2);
    var d = PopulationDecision.decide(inputs, scope(o, InstinctSignals.NONE), o.state, cohorts, List.of(c));
    double instinct = 0, deliberate = 0, threshold = 0;
    for (var cohort : cohorts) {
      instinct += cohort.fraction() * NormalizedUtility.preview(c, cohort.profile());
      deliberate += cohort.fraction() * NormalizedUtility.evaluate(c, cohort.profile(), false).score();
      threshold += cohort.fraction() * cohort.profile().startThreshold();
    }
    var e = d.evaluations().getFirst();
    var influence = scope(o, InstinctSignals.NONE).profile().weights();
    double active = influence.instinctive() + influence.deliberative();
    double expected = (influence.instinctive() * instinct
        + influence.deliberative() * deliberate) / active;
    assertEquals(expected, e.score(), 1e-12,
        "Absent contextual memory must not dilute the population's real cohort utility");
    assertEquals(threshold, e.threshold(), 1e-12);
    assertFalse(e.diagnostics().materialized());
    assertEquals("BrainPipeline/ActionArbiter", e.trace().get("selectionAuthority").getAsString());
    assertEquals(2, e.trace().get("actualCohorts").getAsInt());
    assertEquals(.25, cohorts.getFirst().fraction());
    assertEquals(.75, cohorts.getLast().fraction());
  }

  @Test void representativeBodyGenomeCannotReplaceCohortGenetics() {
    var a = new DecisionCaptureIntegrationTest.Organism();
    var b = new DecisionCaptureIntegrationTest.Organism(); b.genes.set(Genome17.legacy(4567));
    var c = List.of(candidate("PHOTOSYNTHESIZE", .2), candidate("RESPIRATORY_REST", .1));
    var first = PopulationDecision.decide(a.decisionInputs(), scope(a, InstinctSignals.NONE), a.state, cohorts, c);
    var second = PopulationDecision.decide(b.decisionInputs(), scope(b, InstinctSignals.NONE), b.state, cohorts, c);
    for (int i = 0; i < first.evaluations().size(); i++) {
      assertEquals(first.evaluations().get(i).score(), second.evaluations().get(i).score(), 1e-12);
      assertEquals(first.evaluations().get(i).threshold(), second.evaluations().get(i).threshold(), 1e-12);
    }
  }

  @Test void criticalPhysiologyStillRequiresAFeasibleRemedy() {
    var o = new DecisionCaptureIntegrationTest.Organism();
    var signal = new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
        InstinctSignals.Urgency.CRITICAL, 1, 0, Set.of("RESPIRATORY_REST"), "measured deficit");
    var candidates = List.of(candidate("PHOTOSYNTHESIZE", 0).interrupt(true),
        candidate("RESPIRATORY_REST", .8).gate(false, "physical gate"));
    var d = PopulationDecision.decide(o.decisionInputs(), scope(o, new InstinctSignals(List.of(signal))),
        o.state, cohorts, candidates);
    assertNull(d.chosen()); assertNotNull(d.emergency());
    assertTrue(d.evaluations().stream().noneMatch(NormalizedUtility.Evaluation::eligible));
    var feasible = PopulationDecision.decide(o.decisionInputs(), scope(o, new InstinctSignals(List.of(signal))),
        o.state, cohorts, List.of(candidates.getFirst(), candidate("RESPIRATORY_REST", .8)));
    assertEquals("RESPIRATORY_REST", feasible.chosen().candidate().action());
  }
  @Test void populationMixingDoesNotTeachAFalseRewardButLaterChangesStillLearn() {
    var o = new DecisionCaptureIntegrationTest.Organism();
    var action = new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
        "PHOTOSYNTHESIZE", com.taremon.anchorlib.ai.TargetKey.parse(""), 0, 1);
    o.state.adaptation.observe(o.decisionInputs().biology(), action);
    o.state.adaptation.discardObservation();
    o.now += 20; o.hunger = .05;
    o.state.adaptation.observe(o.decisionInputs().biology(), action);
    assertEquals(0, o.state.adaptation.updates());
    o.now += 20; o.hunger = 0;
    o.state.adaptation.observe(o.decisionInputs().biology(), action);
    assertEquals(1, o.state.adaptation.updates());
  }
}
