package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class LocalAttentionParity227Test {
  @Test
  void optimizedAttentionPreservesRankingRotationAndPerceptionCallOrder() {
    for (int seed = 0; seed < 40; seed++)
      for (int size = 0; size < 129; size++) {
        var random = new Random(seed * 1000L + size);
        var input = new ArrayList<Integer>();
        int[] priorities = new int[129];
        double[] distances = new double[129];
        for (int i = 0; i < size; i++) {
          input.add(i);
          priorities[i] = random.nextInt(4);
          distances[i] = random.nextInt(9);
        }
        Collections.shuffle(input, random);
        var id = new UUID(random.nextLong(), random.nextLong());
        long now =
            switch (seed % 4) {
              case 0 -> 0;
              case 1 -> 40;
              case 2 -> Long.MAX_VALUE;
              default -> random.nextLong();
            };
        var before = new ArrayList<Integer>();
        var after = new ArrayList<Integer>();
        var expected =
            ReferenceLocalAttention227.select(
                input,
                id,
                now,
                n -> priorities[n],
                n -> distances[n],
                n -> {
                  before.add(n);
                  return n % 7 != 0;
                });
        var actual =
            LocalAttention.select(
                input,
                id,
                now,
                n -> priorities[n],
                n -> distances[n],
                n -> {
                  after.add(n);
                  return n % 7 != 0;
                });
        assertEquals(expected, actual, "seed=" + seed + " size=" + size);
        assertEquals(before, after, "Perception order remains exact");
      }
  }

  @Test
  void duplicateCandidatesAndImmutableResultsRetainTheirContract() {
    var input = List.of(3, 1, 3, 2, 1);
    var id = new UUID(1, 2);
    var actual = LocalAttention.select(input, id, 0, n -> 0, n -> 0, n -> true);
    assertEquals(
        ReferenceLocalAttention227.select(input, id, 0, n -> 0, n -> 0, n -> true), actual);
    assertThrows(UnsupportedOperationException.class, () -> actual.add(9));
  }
}
