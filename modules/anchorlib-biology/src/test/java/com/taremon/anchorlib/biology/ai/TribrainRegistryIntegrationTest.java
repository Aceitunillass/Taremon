package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Tests the public registry, bounded preparation, real arbiter and execution handover together. */
class TribrainRegistryIntegrationTest {
  private static final class Learning implements BiologyExtensions.Extension {
    final Map<UUID, double[]> values = new HashMap<>();
    final Map<UUID, int[]> reads = new HashMap<>();
    public String id() { return "tribrain-registry-test"; }
    public double utility(UUID id, String action, String target, long now) {
      if (!values.containsKey(id)) return 0;
      reads.get(id)[0]++;
      return action.equals("FAMILIAR") ? values.get(id)[0] : 0;
    }
    public double riskModifier(UUID id, String action, String target, long now) {
      if (!values.containsKey(id)) return 0;
      reads.get(id)[1]++;
      return values.get(id)[1];
    }
  }
  private static final Learning LEARNING = new Learning();
  static { BiologyExtensions.register(LEARNING); }

  private DecisionCaptureIntegrationTest.Organism organism() {
    return new DecisionCaptureIntegrationTest.Organism();
  }
  private NormalizedUtility.Candidate candidate(String name, String target, double benefit) {
    return new NormalizedUtility.Candidate(name, target, Genome17.Primary.RESOURCE,
        benefit, 1, 0, 0, 0, 0, 0, true, "");
  }
  private InstinctSignals emergency() {
    return new InstinctSignals(List.of(new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
        InstinctSignals.Urgency.CRITICAL, 1, 0, Set.of("SURFACE"), "measured air exhaustion")));
  }
  private IntentRegistry<List<NormalizedUtility.Candidate>> registry(double c, InstinctSignals signals) {
    return new IntentRegistry<List<NormalizedUtility.Candidate>>()
        .withBrainContext((o, inputs) -> new DecisionScope(o.anchorId(), "fixture:sea", 17,
            new BrainProfile(o.morph().id(), c, true), signals))
        .register("fixture", (o, list) -> list);
  }

  @Test void actualRegistryUsesFixedProfileAndAllThreeValuesInsteadOfLegacySelection() {
    for (double c : new double[]{0, .5, 1}) {
      var o = organism(); var d = registry(c, InstinctSignals.NONE).decide(o,
          List.of(candidate("FEED", "cell:3", .6)));
      assertNotNull(d.chosen()); var t = d.chosen().trace();
      assertEquals("BrainPipeline/ActionArbiter", t.get("selectionAuthority").getAsString());
      assertEquals("fixture:sea", t.get("dimension").getAsString());
      assertEquals(17, t.get("environmentRevision").getAsLong());
      assertEquals(c, t.get("consciousness").getAsDouble());
      var w = new BrainProfile(o.morph().id(), c, true).weights();
      double active = w.instinctive() + w.deliberative();
      double expectedBaseline = active > 0
          ? (w.instinctive() * t.get("instinctiveValue").getAsDouble()
              + w.deliberative() * t.get("deliberativeValue").getAsDouble()) / active
          : 0;
      double expected = UtilityEngine.unit(expectedBaseline
          + w.subconscious() * t.get("subconsciousValue").getAsDouble());
      assertEquals(expected, d.chosen().score(), 1e-12);
      assertEquals(1, o.state.decisions);
    }
  }

  @Test void aProviderFlagCannotGiveCourtshipPhysicalEmergencyAuthority() {
    var o = organism();
    var d = registry(.5, InstinctSignals.NONE).decide(o,
        List.of(candidate("COURT", "", .01).interrupt(true), candidate("FEED", "cell:2", .9)));
    assertEquals("FEED", d.chosen().candidate().action());
    assertFalse(d.evaluations().getFirst().candidate().hardInterrupt());
  }

  @Test void measuredEmergencySurvivesProposalBudgetAndInterruptsGeneticCommitment() {
    var o = organism();
    o.state.commitment = new UtilityEngine.Commitment("REST", TargetKey.parse(""), o.now, 4);
    var list = new ArrayList<NormalizedUtility.Candidate>();
    for (int i = 0; i < 40; i++) list.add(candidate("COURT" + i, "cell:" + i, 1).interrupt(true));
    list.add(candidate("SURFACE", "", .001));
    var d = registry(1, emergency()).decide(o, list);
    assertEquals(24, d.evaluations().size());
    assertEquals("SURFACE", d.chosen().candidate().action());
    assertTrue(d.chosen().candidate().hardInterrupt());
    assertTrue(d.chosen().score() < d.chosen().threshold());
    assertTrue(d.evaluations().stream().filter(NormalizedUtility.Evaluation::eligible)
        .allMatch(e -> e.candidate().action().equals("SURFACE")));
  }

  @Test void failedPhysicalEmergencyPreflightCannotExecuteUnrelatedRankedFallback() {
    var o = organism(); var r = registry(1, emergency());
    o.state.commitment = new UtilityEngine.Commitment("COURT", TargetKey.parse(""), o.now, 7);
    var d = r.decide(o, List.of(candidate("SURFACE", "block:3", .01), candidate("COURT", "", 1)));
    var attempts = new ArrayList<String>(); var motors = new AtomicInteger();
    assertNull(r.execute(o, d, c -> { attempts.add(c.action()); return "NO_ROUTE"; },
        c -> { motors.incrementAndGet(); return true; }));
    assertEquals(List.of("SURFACE"), attempts); assertEquals(0, motors.get());
    assertTrue(o.state.failures.blocked(TargetKey.parse("block:3"), o.now));
    assertTrue(o.state.commitment.action().isEmpty(), "The unsafe old courtship motor must also be retired");
  }

  @Test void unavailableEmergencyResponseReleasesTheOldCommitmentWithoutFakingSuccess() {
    var o = organism(); var r = registry(.5, emergency());
    o.state.commitment = new UtilityEngine.Commitment("COURT", TargetKey.parse(""), o.now, 4);
    var d = r.decide(o, List.of(candidate("SURFACE", "", 1).gate(false, "no physical air route"),
        candidate("COURT", "", 1)));
    assertNull(d.chosen());
    assertNull(r.execute(o, d, c -> { fail("No candidate may reach preflight"); return "READY"; }, c -> true));
    assertTrue(o.state.commitment.action().isEmpty());
    assertNull(o.state.lastOutcome);
  }

  @Test void capturedAssociationChangesChoiceAtZeroCAndDoublesItsWeightAtOne() {
    double[] deltas = new double[2];
    for (int i = 0; i < 2; i++) {
      var o = organism(); LEARNING.values.put(o.id, new double[]{.2, 0}); LEARNING.reads.put(o.id, new int[2]);
      try {
        var d = registry(i, InstinctSignals.NONE).decide(o,
            List.of(candidate("UNKNOWN", "cell:2", .5), candidate("FAMILIAR", "cell:2", .5)));
        assertEquals("FAMILIAR", d.chosen().candidate().action());
        assertArrayEquals(new int[]{2, 2}, LEARNING.reads.get(o.id), "One read per prepared candidate");
        var t = d.chosen().trace();
        deltas[i] = d.chosen().score() - t.get("baseBiologicalScore").getAsDouble();
      } finally { LEARNING.values.remove(o.id); LEARNING.reads.remove(o.id); }
    }
    assertTrue(deltas[0] > 0); assertEquals(2 * deltas[0], deltas[1], 1e-12);
  }

  @Test void learnedRiskIsCapturedAsSubconsciousValueAndNeverAppliedTwiceToGeneticValues() {
    var first = organism(); var second = organism();
    LEARNING.values.put(second.id, new double[]{0, .6}); LEARNING.reads.put(second.id, new int[2]);
    try {
      var p = candidate("FEED", "cell:2", .7);
      var baseline = registry(.5, InstinctSignals.NONE).decide(first, List.of(p)).chosen();
      var learned = registry(.5, InstinctSignals.NONE).decide(second, List.of(p)).chosen();
      assertNotNull(learned);
      assertEquals(baseline.trace().get("deliberativeValue"), learned.trace().get("deliberativeValue"));
      assertEquals(baseline.trace().get("instinctiveValue"), learned.trace().get("instinctiveValue"));
      assertTrue(learned.trace().get("subconsciousValue").getAsDouble() < 0);
      assertTrue(learned.score() < baseline.score());
    } finally { LEARNING.values.remove(second.id); LEARNING.reads.remove(second.id); }
  }

  @Test void scopedDecisionStillCapturesBiologicalScalarsOnlyOnceForThirtyThreeCandidates() {
    var o = organism(); o.advancingClock = true;
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    for (int i = 0; i < 33; i++) candidates.add(candidate("FEED" + i, "cell:" + i, .7));
    var d = registry(.5, InstinctSignals.NONE).decide(o, candidates);
    assertEquals(24, d.evaluations().size());
    for (String field : List.of("hunger", "energy", "happiness", "health", "threat", "habitat", "hydration", "capabilities", "time"))
      assertEquals(1, o.reads.get(field), field);
    assertEquals(o.lastInputs.biology().simulationTime(), d.chosen().trace().get("simulationTime").getAsLong());
  }

  @Test void hysteresisStillHoldsNegotiableTasksAndExecutionRemainsOneMotorPerCycle() {
    var o = organism();
    o.state.commitment = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), o.now, 9);
    var r = registry(.5, InstinctSignals.NONE);
    var d = r.decide(o, List.of(candidate("FEED", "cell:1", .6), candidate("OTHER", "cell:2", .9)));
    assertEquals("FEED", d.chosen().candidate().action());
    var motors = new AtomicInteger();
    assertNotNull(r.execute(o, d, c -> "READY", c -> true));
    for (int i = 0; i < 2; i++) o.state.brain.pulse(o.id, o.now, 0, () -> "READY", motors::incrementAndGet,
        () -> false, why -> fail(why));
    assertEquals(1, motors.get()); assertEquals(9, o.state.commitment.id());
  }

  @Test void failedTargetCannotRegainEligibilityFromMemoryOrEmergencyAuthority() {
    var o = organism(); o.state.failures.fail(TargetKey.parse("cell:3"), o.now, "real failed route");
    var d = registry(1, emergency()).decide(o, List.of(candidate("SURFACE", "cell:3", 1),
        candidate("COURT", "", 1)));
    assertNull(d.chosen()); assertTrue(d.evaluations().stream().noneMatch(NormalizedUtility.Evaluation::eligible));
  }

  @Test void scopeRequiresAnExplicitCorrectMorphProfileAndCannotBeReconfiguredSilently() {
    var r = registry(.5, InstinctSignals.NONE);
    assertThrows(IllegalStateException.class, () -> r.withBrainContext((o, i) -> null));
    var wrong = new IntentRegistry<List<NormalizedUtility.Candidate>>().withBrainContext((o, i) ->
        new DecisionScope(o.anchorId(), "fixture:sea", 1, new BrainProfile("fixture:other", .5, true), InstinctSignals.NONE));
    assertThrows(IllegalArgumentException.class, () -> wrong.decide(organism(), List.of()));
  }

  @Test void dimensionScopedPlaceLearningSurvivesReloadWithoutTransferringToOtherDimensions() {
    var o = organism(); var m = o.state.adaptation; var snapshot = o.decisionInputs().biology();
    var a = TargetKey.parse("cell:1"); var b = TargetKey.parse("cell:2");
    m.scope(o.id, "fixture:sea"); m.observe(snapshot, o.state.commitment);
    for (int i = 0; i < 8; i++) m.outcome(new ActionOutcome("FEED", a,
        ActionOutcome.Kind.PARTIAL_SUCCESS, 1, 0, 1, 0, "finite observed food"), o.now);
    for (int i = 0; i < 8; i++) m.outcome(new ActionOutcome("FEED", b,
        ActionOutcome.Kind.FAIL_ROUTE, 1, 0, 0, 0, "failed elsewhere"), o.now);
    double local = m.modifier("FEED", a, snapshot, 1);
    var copy = new AdaptiveExperience(); copy.load(m.save()); copy.scope(o.id, "fixture:sea");
    assertEquals(local, copy.modifier("FEED", a, snapshot, 1), 1e-12);
    copy.scope(o.id, "fixture:other");
    assertTrue(copy.modifier("FEED", a, snapshot, 1) < local);
    copy.scope(o.id, "fixture:sea"); assertEquals(local, copy.modifier("FEED", a, snapshot, 1), 1e-12);
  }

  @Test void outsideAnchorLocalPlaceScopeAlsoSurvivesReload() {
    var o = organism(); var m = o.state.adaptation; var snapshot = o.decisionInputs().biology();
    var at = TargetKey.parse("block:9");
    m.scope(null, "fixture:sea"); m.observe(snapshot, o.state.commitment);
    m.outcome(new ActionOutcome("FEED", at, ActionOutcome.Kind.PARTIAL_SUCCESS, 1, 0, 1, 0, "food"), o.now);
    var copy = new AdaptiveExperience(); copy.load(m.save()); copy.scope(null, "fixture:sea");
    assertEquals(m.modifier("FEED", at, snapshot, 1), copy.modifier("FEED", at, snapshot, 1), 1e-12);
  }

  @Test void executorCannotRollBackAReplacementWithTheSameActionAndTargetButANewIdentity() {
    var o = organism(); var r = registry(.5, InstinctSignals.NONE);
    var d = r.decide(o, List.of(candidate("FEED", "cell:1", .7)));
    var replacement = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), o.now, 99);
    assertNull(r.execute(o, d, c -> "READY", c -> { o.state.commitment = replacement; return false; }));
    assertSame(replacement, o.state.commitment);
  }

  @Test void urgentNutritionValuesRealLocalForageWithoutInventingARemoteMeal() {
    var o = organism(); o.hunger = .9;
    var signal = new InstinctSignals.Signal(InstinctSignals.Hazard.NUTRITION, InstinctSignals.Urgency.URGENT,
        .9, Double.POSITIVE_INFINITY, Set.of("FORAGE"), "measured severe hunger");
    var d = registry(.5, new InstinctSignals(List.of(signal))).decide(o,
        List.of(candidate("FORAGE", "cell:1", .5), candidate("FORAGE", "cell:2", .5).target("cell:2", .5, 0)));
    var local = d.evaluations().stream().filter(e -> e.candidate().target().equals("cell:1")).findFirst().orElseThrow();
    var remote = d.evaluations().stream().filter(e -> e.candidate().target().equals("cell:2")).findFirst().orElseThrow();
    assertEquals(1, local.trace().get("instinctiveValue").getAsDouble());
    assertTrue(remote.trace().get("instinctiveValue").getAsDouble() < 1);
    assertEquals("cell:1", d.chosen().candidate().target());
    for (double consciousness : new double[]{0, 1}) {
      var next = organism(); next.hunger = .9;
      var choice = registry(consciousness, new InstinctSignals(List.of(signal))).decide(next,
          List.of(candidate("FORAGE", "cell:1", .21), candidate("SURVEY", "cell:2", 1)));
      assertEquals(consciousness == 0 ? "FORAGE" : "SURVEY", choice.chosen().candidate().action(),
          "Urgency remains negotiable: high-C deliberation can prefer a larger benefit");
      assertFalse(choice.chosen().candidate().hardInterrupt());
    }
  }

  @Test void knownFoodAccessCompetesAsNutritionWithoutClaimingImmediateIntake() {
    var o = organism(); o.hunger = .9;
    var signal = new InstinctSignals.Signal(InstinctSignals.Hazard.NUTRITION, InstinctSignals.Urgency.URGENT,
        .9, Double.POSITIVE_INFINITY, Set.of("FORAGE"), "observed hunger");
    var access = candidate("PREPARE_ACCESS", "block:7", 1).nutritionAccess(true);
    assertFalse(LifeGoalRisk.foodAvailable(List.of(access)), "A route is not an immediately available meal");
    var d = registry(.5, new InstinctSignals(List.of(signal))).decide(o,
        List.of(candidate("FORAGE", "cell:1", .55), access));
    assertEquals("PREPARE_ACCESS", d.chosen().candidate().action());
    assertEquals(1, d.chosen().trace().get("instinctiveValue").getAsDouble());
    assertFalse(d.chosen().candidate().hardInterrupt());
    assertEquals(0, o.state.adaptation.updates(), "Proposing access must not fabricate a learning reward");
    var unknown = registry(.5, new InstinctSignals(List.of(signal))).decide(organism(),
        List.of(candidate("FORAGE", "cell:1", .55), candidate("PREPARE_ACCESS", "block:7", 1).nutritionAccess(false)));
    assertEquals("FORAGE", unknown.chosen().candidate().action());
  }

  @Test void preparatoryNutritionCannotOverrideBlockedGeometryOrARealRespiratoryEmergency() {
    var blocked = candidate("PREPARE_ACCESS", "block:7", 1).nutritionAccess(true).gate(false, "no physical exit");
    assertFalse(LifeGoalRisk.nutritionResponse(blocked));
    var d = registry(1, emergency()).decide(organism(), List.of(
        candidate("PREPARE_ACCESS", "block:8", 1).nutritionAccess(true), candidate("SURFACE", "", .2), blocked));
    assertEquals("SURFACE", d.chosen().candidate().action());
    assertTrue(d.evaluations().stream().filter(e -> e.candidate().action().equals("PREPARE_ACCESS"))
        .noneMatch(NormalizedUtility.Evaluation::eligible));
  }

  @Test void concurrentUrgentNeedsDoNotDependOnTheOrderTheirSensorsReportedThem() {
    var food = new InstinctSignals.Signal(InstinctSignals.Hazard.NUTRITION, InstinctSignals.Urgency.URGENT,
        .9, Double.POSITIVE_INFINITY, Set.of("FORAGE"), "measured hunger");
    var water = new InstinctSignals.Signal(InstinctSignals.Hazard.HYDRATION, InstinctSignals.Urgency.URGENT,
        .8, Double.POSITIVE_INFINITY, Set.of("DRINK"), "measured thirst");
    var candidates = List.of(candidate("FORAGE", "cell:1", .7), candidate("DRINK", "cell:2", .7),
        candidate("SURVEY", "cell:3", 1));
    var first = registry(.5, new InstinctSignals(List.of(food, water))).decide(organism(), candidates);
    var second = registry(.5, new InstinctSignals(List.of(water, food))).decide(organism(), candidates);
    for (var e : first.evaluations()) {
      var other = second.evaluations().stream().filter(x -> x.candidate().action().equals(e.candidate().action())).findFirst().orElseThrow();
      assertEquals(e.score(), other.score(), 1e-12);
    }
    assertEquals(first.chosen().candidate().action(), second.chosen().candidate().action());
  }
}

