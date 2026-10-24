package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.organism.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssociativeLearningTest {
  static BiologicalSnapshot frame(long t, double hunger, double energy) {
    return new BiologicalSnapshot(
        new UUID(0, 1),
        t,
        hunger,
        energy,
        .8,
        1,
        0,
        .8,
        "ADULT",
        0,
        GeneticProfile.of(Genome17.baseline()),
        "",
        TargetKey.parse(""),
        0,
        "GROUND",
        "",
        "");
  }

  static ActionOutcome meal(String target, double benefit, double damage) {
    return new ActionOutcome(
        "FEED",
        TargetKey.parse(target),
        ActionOutcome.Kind.SUCCESS,
        20,
        .01,
        benefit,
        damage,
        "paid matter");
  }

  @Test
  void observedPlacesLearnDifferentOutcomesAndReverseWhenRewardsChange() {
    var b = new AdaptiveExperience();
    b.observe(frame(0, .8, .7), UtilityEngine.Commitment.empty());
    for (int i = 0; i < 30; i++) {
      b.outcome(meal("cell:1", .3, 0), i * 20);
      b.outcome(meal("cell:2", 0, .1), i * 20);
    }
    assertTrue(
        b.modifier("FEED", TargetKey.parse("cell:1"), frame(600, .8, .7), 1)
            > b.modifier("FEED", TargetKey.parse("cell:2"), frame(600, .8, .7), 1));
    for (int i = 30; i < 60; i++) {
      b.outcome(meal("cell:1", 0, .1), i * 20);
      b.outcome(meal("cell:2", .3, 0), i * 20);
    }
    assertTrue(
        b.modifier("FEED", TargetKey.parse("cell:2"), frame(1200, .8, .7), 1)
            > b.modifier("FEED", TargetKey.parse("cell:1"), frame(1200, .8, .7), 1));
    var copy = new AdaptiveExperience();
    copy.load(b.save());
    assertEquals(b.save(), copy.save());
    assertEquals(
        0, new AdaptiveExperience().updates(), "offspring gets predispositions, not memories");
  }

  @Test
  void damagedSuccessfulMealCanBeAnUnfavourableExperience() {
    var b = new AdaptiveExperience();
    b.observe(frame(0, .8, .7), UtilityEngine.Commitment.empty());
    for (int i = 0; i < 20; i++) b.outcome(meal("cell:1", .05, .2), i);
    assertTrue(b.modifier("FEED", TargetKey.parse("cell:1"), frame(20, .8, .7), 1) < 0);
  }

  @Test
  void physiologyCannotCreditANewCommitmentForAnotherActionsInterval() {
    var b = new AdaptiveExperience();
    var a = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), 0, 1);
    b.observe(frame(0, .8, .7), a);
    b.observe(frame(20, .6, .8), new UtilityEngine.Commitment("REST", TargetKey.parse(""), 0, 2));
    assertEquals(0, b.size());
  }

  @Test
  void paidSuccessIsNotCountedAgainAsPositivePhysiology() {
    var b = new AdaptiveExperience();
    var a = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), 0, 1);
    b.observe(frame(0, .8, .7), a);
    b.outcome(meal("cell:1", .1, 0), 10);
    long n = b.updates();
    b.observe(frame(20, .6, .8), a);
    assertEquals(n, b.updates());
  }

  @Test
  void repeatedClockCannotCorruptTheNextPhysiologicalBaseline() {
    var a = new AdaptiveExperience();
    var b = new AdaptiveExperience();
    var c = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:1"), 0, 1);
    a.observe(frame(0, .8, .7), c);
    b.observe(frame(0, .8, .7), c);
    a.observe(frame(0, .1, .9), c);
    a.observe(frame(-1, .1, .9), c);
    a.observe(frame(20, .6, .8), c);
    b.observe(frame(20, .6, .8), c);
    assertEquals(b.save(), a.save());
  }

  @Test
  void boundedInspectorOmitsIdentityAndNormalizesPreferences() {
    var b = new AdaptiveExperience();
    b.observe(frame(0, .8, .7), UtilityEngine.Commitment.empty());
    for (int i = 0; i < 200; i++) b.outcome(meal("cell:" + i, .2, 0), i);
    var d = b.diagnostics(200);
    assertTrue(b.size() <= 48);
    assertEquals(6, d.getAsJsonArray("Recent experiences").size());
    assertFalse(d.toString().contains("00000000-0000"));
    assertFalse(d.toString().contains("cell:"));
    for (var e : d.getAsJsonArray("Learned preferences")) {
      double v = e.getAsJsonObject().get("Preference").getAsDouble();
      assertTrue(v >= 0 && v <= 1);
    }
  }

  @Test
  void capabilitiesAreComposableAndGateMechanicsBeforeAnyLearning() {
    var c =
        new NormalizedUtility.Candidate(
            "BURROW_MAINTENANCE", "", Genome17.Primary.RESOURCE, 1, 1, 0, 0, 0, 0, 0, true, "");
    var tags =
        CreatureCapabilities.of(CreatureCapabilities.Tag.SWIM, CreatureCapabilities.Tag.WALK);
    assertTrue(tags.has(CreatureCapabilities.Tag.SWIM));
    assertTrue(tags.has(CreatureCapabilities.Tag.WALK));
    assertFalse(CapabilityRequirements.apply(c, tags).allowed());
    assertTrue(CapabilityRequirements.apply(c, tags.with(CreatureCapabilities.Tag.DIG)).allowed());
  }

  @Test
  void anchorLocalCellIdentitiesDoNotTransferPlaceMemoriesBetweenAnchors() {
    var b = new AdaptiveExperience();
    b.scope(new UUID(1, 1));
    b.observe(frame(0, .8, .7), UtilityEngine.Commitment.empty());
    for (int i = 0; i < 30; i++) {
      b.outcome(meal("cell:1", .3, 0), i);
      b.outcome(meal("cell:2", 0, .1), i);
    }
    var f = frame(40, .8, .7);
    assertTrue(
        b.modifier("FEED", TargetKey.parse("cell:1"), f, 1)
            > b.modifier("FEED", TargetKey.parse("cell:2"), f, 1));
    var saved = b.save();
    b.load(saved);
    b.scope(new UUID(1, 1));
    assertEquals(saved, b.save(), "same Anchor by value after reload preserves place memory");
    assertTrue(
        b.modifier("FEED", TargetKey.parse("cell:1"), f, 1)
            > b.modifier("FEED", TargetKey.parse("cell:2"), f, 1));
    b.scope(new UUID(2, 2));
    assertEquals(
        b.modifier("FEED", TargetKey.parse("cell:1"), f, 1),
        b.modifier("FEED", TargetKey.parse("cell:2"), f, 1));
  }
}
