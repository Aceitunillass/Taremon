package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.ai.UtilityEngine;

class HabitatSeekingTest {
  @Test
  void acceptsSuccessiveHundredthImprovementsButNotEqualOrWorse() {
    assertTrue(HabitatSeeking.better(.62, .63));
    assertTrue(HabitatSeeking.better(.63, .64));
    assertTrue(HabitatSeeking.better(.99, 1));
    assertFalse(HabitatSeeking.better(.62, .629));
    assertFalse(HabitatSeeking.better(.62, .62));
    assertFalse(HabitatSeeking.better(.62, .5));
    assertFalse(HabitatSeeking.better(1, 1));
    assertFalse(HabitatSeeking.better(Double.NaN, .63));
    assertEquals(.63, HabitatSeeking.target(.62), 1e-9);
  }

  @Test
  void destinationsComeOnlyFromFreshPersonallyOccupiedPositions() {
    var m = new HabitatMemory();
    assertTrue(m.better(.62, 100).isEmpty());
    m.observe(1, .63, .1, 100, new Vec3(3, 0, 0));
    m.observe(2, .64, .1, 100, new Vec3(6, 0, 0));
    m.observe(3, .8, .1, 100);
    m.observe(4, .61, .1, 100, new Vec3(0, 0, 3));
    var better = m.better(.62, 200);
    assertEquals(2, better.size());
    assertEquals(.64, better.get(0).score());
    assertEquals(new Vec3(6, 0, 0), better.get(0).position());
    assertTrue(m.better(.62, 2501).isEmpty());
  }

  @Test
  void observationPositionsPersistAndOlderSavesRemainUsable() {
    var m = new HabitatMemory();
    m.observe(1, .63, .1, 100, new Vec3(3, 0, 0));
    m.observe(2, .9, .1, 100);
    var n = new net.minecraft.nbt.CompoundTag();
    m.save(n);
    var loaded = new HabitatMemory();
    loaded.load(n);
    assertEquals(new Vec3(3, 0, 0), loaded.better(.62, 200).getFirst().position());
    assertEquals(.9, loaded.recall(2, 200).score());
    assertEquals(1, loaded.better(.62, 200).size());
  }

  private NormalizedUtility.Candidate c(
      String a, Genome17.Primary n, double benefit, boolean allowed) {
    return new NormalizedUtility.Candidate(a, "", n, benefit, 1, 0, 0, 0, 0, 0, allowed, "test");
  }

  @Test
  void habitatCanWinOnEvidenceWithoutAnAbsoluteReproductionTier() {
    var habitat = c("HABITAT", Genome17.Primary.ENVIRONMENT, .85, true);
    var sex = c("COURT", Genome17.Primary.REPRODUCTION, .6, true);
    var survival = c("FEED", Genome17.Primary.RESOURCE, .6, true);
    var profile = GeneticProfile.of(Genome17.baseline());
    for (var proposals :
        List.of(
            List.of(sex, survival, habitat),
            List.of(sex.gate(false, "no mate"), survival, habitat),
            List.of(sex.gate(false, "no mate"), survival.gate(false, "no food"), habitat))) {
      var d =
          NormalizedUtility.decide(
              proposals,
              profile,
              UtilityEngine.Commitment.empty(),
              UUID.randomUUID(),
              100,
              null,
              true);
      assertNotNull(d.chosen());
      assertEquals("HABITAT", d.chosen().candidate().action());
    }
  }

  @org.junit.jupiter.api.Test
  void localProbesRemainAvailableInSmallHabitatsAndForBabies() {
    for (boolean baby : new boolean[] {false, true})
      for (int failures : new int[] {0, 3, 100}) {
        boolean near = false;
        for (int i = 0; i < 24; i++) {
          double d = HabitatSeeking.probeDistance(i, baby, failures);
          org.junit.jupiter.api.Assertions.assertTrue(d > .9 && d <= 14);
          near |= d < 2;
        }
        org.junit.jupiter.api.Assertions.assertTrue(
            near, "Failed distant probes must not eliminate short movement");
      }
  }
}
