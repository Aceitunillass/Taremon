package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SalientMemoryTest {
  private static final UUID ACTOR = new UUID(0, 1), ANCHOR = new UUID(0, 2);
  private static final TargetKey TARGET = TargetKey.parse("cell:3");
  private static final SalientMemory.Scope SCOPE = new SalientMemory.Scope(ACTOR, ANCHOR, "test:sea");
  private BiologicalSnapshot frame(long time) {
    return new BiologicalSnapshot(ACTOR, time, .8, .7, .8, 1, 0, .8, "ADULT", 0,
        GeneticProfile.of(Genome17.baseline()), "FEED", TARGET, 0, "GROUND", "", "");
  }
  private void record(SalientMemory m, String action, double reward, long now) {
    m.remember(SCOPE, frame(0), "HUNGRY", action, TARGET, ActionOutcome.Kind.SUCCESS,
        reward, 0, 20, now, 1);
  }
  private ActionOutcome meal() {
    return new ActionOutcome("FEED", TARGET, ActionOutcome.Kind.SUCCESS, 20, .01, .5, 0, "paid meal");
  }
  private AdaptiveExperience learner() {
    var b = new AdaptiveExperience(); b.scope(ANCHOR, "test:sea");
    b.observe(frame(0), new UtilityEngine.Commitment("FEED", TARGET, 0, 1)); return b;
  }

  @Test void singleExceptionalExperienceConsolidatesAndCopiesObservation() {
    var m = new SalientMemory(); record(m, "FEED", 1, 20);
    var e = m.entries().getFirst();
    assertTrue(e.consolidation() >= .8); assertEquals(0, e.stimulus().observedAt());
    assertEquals(.8, e.stimulus().hunger()); assertEquals(20, e.duration());
    assertEquals(SCOPE, e.scope()); assertEquals(TARGET, e.target());
    assertThrows(UnsupportedOperationException.class, () -> m.entries().clear());
  }
  @Test void repetitionsAccumulateWithoutErasingOppositeValence() {
    var m = new SalientMemory(); record(m, "FEED", .2, 1);
    double initial = m.entries().getFirst().consolidation();
    for (int i = 2; i <= 10; i++) record(m, "FEED", .2, i);
    record(m, "FEED", -.7, 11);
    assertEquals(2, m.entries().size());
    var good = m.entries().stream().filter(e -> e.valence() > 0).findFirst().orElseThrow();
    assertEquals(10, good.repetitions()); assertTrue(good.consolidation() > initial);
    assertEquals(200, good.duration());
    assertTrue(m.entries().stream().anyMatch(e -> e.valence() < 0));
  }
  @Test void capacityAndSymmetricEvictionRetainStrongPositiveAndNegativeEvidence() {
    var m = new SalientMemory(); record(m, "GOOD", 1, 1); record(m, "BAD", -1, 2);
    for (int i = 0; i < 1000; i++) record(m, "ordinary" + i, .1, i + 3);
    assertEquals(12, m.entries().size());
    assertTrue(m.entries().stream().anyMatch(e -> e.action().equals("GOOD")));
    assertTrue(m.entries().stream().anyMatch(e -> e.action().equals("BAD")));
    int size = m.entries().size(); record(m, "trivial", .01, 1004);
    assertEquals(size, m.entries().size());
    assertTrue(m.entries().stream().noneMatch(e -> e.action().equals("trivial")));
  }
  @Test void confidenceCannotCrossOrganismAnchorDimensionOrContext() {
    var m = new SalientMemory(); record(m, "FEED", 1, 1);
    assertTrue(m.confidence(SCOPE, "FEED", TARGET, "HUNGRY", 2) > 0);
    for (var scope : List.of(new SalientMemory.Scope(UUID.randomUUID(), ANCHOR, "test:sea"),
        new SalientMemory.Scope(ACTOR, UUID.randomUUID(), "test:sea"),
        new SalientMemory.Scope(ACTOR, ANCHOR, "test:other")))
      assertEquals(0, m.confidence(scope, "FEED", TARGET, "HUNGRY", 2));
    assertEquals(0, m.confidence(SCOPE, "FEED", TARGET, "BALANCED", 2));
    assertEquals(0, m.confidence(SCOPE, "FEED", TargetKey.parse("cell:4"), "HUNGRY", 2));
  }
  @Test void duplicateOutcomeIsIgnoredAcrossReloadButDistinctObservationTrains() {
    var b = learner(); var o = meal();
    assertTrue(b.outcome(o, 1, ACTOR)); var saved = b.save();
    assertFalse(b.outcome(o, 2, ACTOR)); assertEquals(saved, b.save());
    var loaded = new AdaptiveExperience(); loaded.load(saved);
    assertFalse(loaded.outcome(o, 3, ACTOR)); assertEquals(saved, loaded.save());
    assertTrue(loaded.outcome(meal(), 4, ACTOR)); assertEquals(2, loaded.updates());
  }
  @Test void measuredOutcomeAndPhysiologicalIntervalDoNotDoubleTrain() {
    var b = learner(); b.outcome(meal(), 1);
    b.observe(frame(20), new UtilityEngine.Commitment("FEED", TARGET, 0, 1));
    assertEquals(1, b.updates()); assertEquals(1, b.salientEpisodes().size());
  }
  @Test void associativeModeLearnsAtZeroConsciousnessWithoutRetainingEpisodes() {
    var profile = new BrainProfile("test:aggregate", 0, true, BrainProfile.MemoryMode.ASSOCIATIVE);
    var b = learner(); b.memoryMode(profile.memoryMode()); b.outcome(meal(), 1);
    assertEquals(1, b.updates()); assertTrue(b.size() > 0); assertTrue(b.salientEpisodes().isEmpty());
    assertTrue(b.modifier("FEED", TARGET, frame(2), 1) > 0);
    assertTrue(profile.weights().subconscious() > 0);
  }
  @Test void receiptWindowAndEpisodesAreBoundedAndRoundTripExactly() {
    var m = new SalientMemory(); UUID last = null;
    for (int i = 0; i < 100; i++) { last = UUID.randomUUID(); assertTrue(m.accept(last)); }
    record(m, "FEED", .5, 1); var saved = m.save();
    var loaded = new SalientMemory(); loaded.load(saved);
    assertEquals(64, loaded.receiptCount()); assertFalse(loaded.accept(last));
    assertEquals(saved, loaded.save()); assertEquals(m.entries(), loaded.entries());
  }
  @Test void malformedOptionalEvidenceDoesNotRestoreEpisodes() {
    var m = new SalientMemory(); record(m, "FEED", 1, 1);
    var saved = m.save(); saved.getList("Episodes", Tag.TAG_COMPOUND).getCompound(0).putDouble("Valence", Double.NaN);
    var loaded = new SalientMemory(); loaded.load(saved); assertTrue(loaded.entries().isEmpty());
    saved.putInt("Version", 99); loaded.load(saved); assertEquals(0, loaded.receiptCount());
  }
  @Test void legacyAssociationsLoadWithoutFabricatingEvidence() {
    var b = learner(); b.outcome(meal(), 1); var legacy = b.save(); legacy.remove("SalientMemory");
    for (int version : List.of(1, 2)) {
      legacy.putInt("Version", version); var loaded = new AdaptiveExperience(); loaded.load(legacy);
      assertTrue(loaded.size() > 0); assertTrue(loaded.salientEpisodes().isEmpty());
    }
  }
  @Test void inspectorDoesNotExposeSpatialAddressesOrIdentity() {
    var b = learner(); b.outcome(meal(), 1); String json = b.diagnostics(2).toString();
    assertFalse(json.contains("cell:")); assertFalse(json.contains(ACTOR.toString()));
    assertFalse(json.contains(ANCHOR.toString()));
  }
}
