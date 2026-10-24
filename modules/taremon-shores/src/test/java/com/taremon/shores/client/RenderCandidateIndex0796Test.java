package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.BiologyNetwork;
import java.util.*;
import org.junit.jupiter.api.Test;

class RenderCandidateIndex0796Test {
  private static BiologyNetwork.Cell cell(float phyto, float zoo, float detritus, float dissolved) {
    var variants = new ArrayList<Float>(Collections.nCopies(26, 0f));
    variants.set(0, 1f);
    return new BiologyNetwork.Cell(0, 1, 0, 42, .5f, 1f,
        phyto, zoo, detritus, dissolved, 1f, 0f, 0f, 1f,
        List.of(), BiologyNetwork.State.DEFAULT, BiologyNetwork.State.DEFAULT, variants);
  }

  @Test
  void candidateIndexExactlyMatchesLegacyPredicateAcrossResourceCombinations() {
    float[] values = {-1f, 0f, Float.MIN_VALUE, .00001f, .2f, 1f, 100f};
    for (float p : values)
      for (float z : values)
        for (float d : values)
          for (float a : values) {
            var c = cell(p, z, d, a);
            boolean legacy = c.phyto() > 0 || c.zoo() > 0 || c.detritus() > 0
                || c.abiotic() > 0 || !c.individuals().isEmpty();
            assertEquals(legacy, BiologyRenderer.renderCandidate(c));
          }
    assertFalse(BiologyRenderer.renderCandidate(null));
  }
}
