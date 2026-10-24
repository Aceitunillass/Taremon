package com.taremon.anchorlib.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class Audit079Test {
  private UtilityEngine.Scored row(String a, double score, boolean eligible, boolean interrupt) {
    var p =
        new UtilityEngine.ActionProposal(
            a,
            TargetKey.parse("cell:1"),
            "TEST",
            .8,
            0,
            0,
            0,
            0,
            0,
            UtilityEngine.Profile.GENERAL,
            true,
            "",
            interrupt);
    return new UtilityEngine.Scored(
        p, .8, 0, 0, score, eligible, eligible ? "" : "biological threshold");
  }

  private final UtilityEngine.Policy policy = new UtilityEngine.Policy(.2, .1, 40, .05, .05);

  @Test
  void ineligibleBiologicalOptionsCannotWinEvenWithHighScoresOrInterruptFlags() {
    var legal = row("REST", .4, true, false);
    for (boolean interrupt : new boolean[] {false, true}) {
      var rejected = row("HUNT", .95, false, interrupt);
      assertSame(
          legal,
          UtilityEngine.select(
                  List.of(rejected, legal), UtilityEngine.Commitment.empty(), policy, 0)
              .chosen());
    }
  }

  @Test
  void nonfiniteInterruptCannotWin() {
    for (double score :
        new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
      var legal = row("REST", .4, true, false);
      assertSame(
          legal,
          UtilityEngine.select(
                  List.of(row("ESCAPE", score, true, true), legal),
                  UtilityEngine.Commitment.empty(),
                  policy,
                  0)
              .chosen());
    }
  }

  @Test
  void aFutureCommitmentCannotLockAnAnimalAfterClockRollback() {
    var current = row("MOVE", .4, true, false);
    var better = row("EAT", .9, true, false);
    assertSame(
        better,
        UtilityEngine.select(
                List.of(current, better),
                new UtilityEngine.Commitment("MOVE", TargetKey.parse("cell:1"), 10000, 1),
                policy,
                0)
            .chosen());
  }

  @Test
  void allocationFreeJitterIsBitIdenticalToPriorRandom() {
    var rng = new Random(79);
    for (int i = 0; i < 20000; i++) {
      var id = new UUID(rng.nextLong(), rng.nextLong());
      long now = rng.nextInt(100000);
      String action = "A" + i;
      var target = new TargetKey.CellTarget(i);
      long seed =
          id.getMostSignificantBits()
              ^ id.getLeastSignificantBits()
              ^ (now / 200) * 0x9e3779b97f4a7c15L
              ^ action.hashCode()
              ^ target.hashCode();
      assertEquals(
          new Random(seed).nextDouble() * .03 - .015,
          UtilityEngine.ambientJitter(id, now, action, target));
    }
  }

  @Test
  void rollbackDoesNotKeepAFutureFailureBlocked() {
    var m = new FailedTargetMemory();
    var k = TargetKey.parse("cell:7");
    m.fail(k, 10000, "NO_ROUTE");
    assertFalse(m.blocked(k, 1));
    m.fail(k, 1, "NO_ROUTE");
    assertEquals(1, m.entries().get(k).count());
    assertEquals(401, m.entries().get(k).until());
  }

  @Test
  void malformedFailureCounterCannotWrapIntoShortCooldown() {
    var m = new FailedTargetMemory();
    var k = TargetKey.parse("cell:7");
    m.fail(k, 1, "NO_ROUTE");
    var t = m.save();
    t.getList("Entries", 10).getCompound(0).putInt("Count", Integer.MAX_VALUE);
    m.load(t);
    m.fail(k, 2, "NO_ROUTE");
    assertEquals(1602, m.entries().get(k).until());
    assertTrue(m.entries().get(k).count() > 0, "Failure counters never wrap negative");
  }

  @Test
  void boundedNearestSelectionMatchesFullSortIncludingLexicalUuidTies() {
    var rng = new Random(79);
    var index = new SpatialIndex<String>(4);
    record P(UUID id, double x, double y, double z, String v) {}
    var all = new ArrayList<P>();
    for (int i = 0; i < 3000; i++) {
      var id = new UUID(rng.nextLong(), rng.nextLong());
      var p = new P(id, rng.nextInt(7) - 3, rng.nextInt(7) - 3, rng.nextInt(7) - 3, "v" + i);
      all.add(p);
      index.update(id, p.x, p.y, p.z, p.v);
    }
    for (int max : new int[] {1, 7, 16, 100, 4000}) {
      var expected =
          all.stream()
              .sorted(
                  Comparator.comparingDouble((P p) -> p.x * p.x + p.y * p.y + p.z * p.z)
                      .thenComparing(p -> p.id.toString()))
              .limit(max)
              .map(P::v)
              .toList();
      assertEquals(expected, index.query(0, 0, 0, 8, max, v -> true));
    }
  }
}
