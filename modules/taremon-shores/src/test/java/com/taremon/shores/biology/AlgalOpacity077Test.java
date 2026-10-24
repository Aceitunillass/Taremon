package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlgalOpacity077Test {
  @Test
  void livingTissueIsOpaqueAtEveryGrowthStageAndPhenotype() {
    for (byte m = 0; m < AlgalMorph.count(); m++)
      for (byte v = 0; v < 26; v++)
        for (float mass : new float[] {.01f, .1f, .5f, 1f}) {
          var individual =
              new BiologyNetwork.Individual(
                  new UUID(1, 2), (byte) 0, 7, 0, 0, 0, (byte) 1, mass, 1, v, 1, m, 1);
          int[] faces = {0};
          AlgalGeometry.emit(
              individual,
              (g, c, t, mode, x, u) -> {
                assertEquals(255, c >>> 24);
                faces[0]++;
              });
          assertTrue(faces[0] > 0);
        }
  }
}
