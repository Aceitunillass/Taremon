package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdaptiveExperienceTest {
  private BiologicalSnapshot frame(long t, double hunger, double energy) {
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

  @Test
  void realNutritionLearnsInContextAndPersistsWithoutCrossIndividualLeakage() {
    var brain = new AdaptiveExperience();
    brain.observe(frame(0, .9, .7), UtilityEngine.Commitment.empty());
    for (int i = 1; i <= 15; i++)
      brain.outcome(
          new ActionOutcome(
              "FEED",
              TargetKey.parse("cell:0"),
              ActionOutcome.Kind.SUCCESS,
              40,
              .01,
              .2,
              0,
              "food consumed"),
          i);
    assertTrue(brain.modifier("FEED", frame(20, .9, .7), 1) > .03);
    assertEquals(0, brain.modifier("FEED", frame(20, .1, .7), 1));
    assertEquals(0, new AdaptiveExperience().modifier("FEED", frame(20, .9, .7), 1));
    var loaded = new AdaptiveExperience();
    loaded.load(brain.save());
    assertEquals(
        brain.modifier("FEED", frame(20, .9, .7), 1),
        loaded.modifier("FEED", frame(20, .9, .7), 1));
  }

  @Test
  void failureIsBoundedAndFadesWhileNoBenefitCompletionIsNotRewarded() {
    var b = new AdaptiveExperience();
    b.observe(frame(0, .9, .7), UtilityEngine.Commitment.empty());
    for (int i = 0; i < 100; i++)
      b.outcome(
          new ActionOutcome(
              "HUNT",
              TargetKey.parse("cell:0"),
              ActionOutcome.Kind.FAIL_ROUTE,
              40,
              0,
              0,
              0,
              "blocked"),
          i);
    double now = b.modifier("HUNT", frame(100, .9, .7), 1);
    assertTrue(now < 0 && now >= -.14);
    assertTrue(Math.abs(b.modifier("HUNT", frame(100000, .9, .7), 1)) < Math.abs(now));
    var fresh = new AdaptiveExperience();
    fresh.outcome(
        new ActionOutcome(
            "FEED",
            TargetKey.parse("cell:0"),
            ActionOutcome.Kind.SUCCESS,
            40,
            0,
            0,
            0,
            "animation only"),
        0);
    assertEquals(0, fresh.size());
  }

  @Test
  void physiologyProgressTrainsButPauseAndClockRollbackCannotTrain() {
    var b = new AdaptiveExperience();
    var action = new UtilityEngine.Commitment("FEED", TargetKey.parse("cell:0"), 0, 1);
    b.observe(frame(0, .9, .7), action);
    b.observe(frame(20, .7, .8), action);
    assertTrue(b.modifier("FEED", frame(20, .7, .8), 1) > 0);
    var before = b.save();
    b.observe(frame(20, .1, .9), action);
    assertEquals(before, b.save());
    b.observe(frame(10, .1, .9), action);
    assertEquals(before, b.save());
  }

  @Test
  void learnedActionCannotBypassPhysicalGateOrCreateASatiatedNeed() {
    var b = new AdaptiveExperience();
    var s = frame(0, .9, .7);
    b.observe(s, UtilityEngine.Commitment.empty());
    for (int i = 0; i < 100; i++)
      b.outcome(
          new ActionOutcome(
              "FEED", TargetKey.parse("cell:0"), ActionOutcome.Kind.SUCCESS, 40, 0, 1, 0, "ate"),
          i);
    var food =
        new NormalizedUtility.Candidate(
            "FEED", "cell:0", Genome17.Primary.RESOURCE, 1, 1, 0, 0, 0, 0, 0, false, "empty cell");
    var d =
        NormalizedUtility.decide(
            List.of(food),
            s.genome(),
            UtilityEngine.Commitment.empty(),
            s.organismId(),
            100,
            null,
            false,
            b,
            s);
    assertNull(d.chosen());
    assertEquals(0, b.modifier("FEED", s, 0));
  }

  @Test
  void malformedMemoryIsIgnoredAndCapacityIsPerBrainNotPerPopulation() {
    var b = new AdaptiveExperience();
    var t = new CompoundTag();
    t.putInt("Version", 1);
    var rows = new ListTag();
    for (int i = 0; i < 100; i++) {
      var row = new CompoundTag();
      row.putString("Key", "BALANCED/" + i);
      row.putDouble("Value", i == 0 ? Double.NaN : 1);
      row.putInt("Samples", 3);
      rows.add(row);
    }
    t.put("Experiences", rows);
    b.load(t);
    assertTrue(b.size() <= 48);
  }
}
