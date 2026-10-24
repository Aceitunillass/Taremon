package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import com.taremon.anchorlib.biology.genetics.*;

class UtilityPreviewTest {
  @Test
  void cheapPreviewPreservesOldOrderingFormulaWithoutBuildingInspectorJson() {
    var random = new Random(5050);
    for (int i = 0; i < 1000; i++) {
      var g = GeneticProfile.of(Genome17.baseline());
      var c =
          new NormalizedUtility.Candidate(
              "HABITAT",
              "cell:1",
              Genome17.Primary.values()[i % Genome17.Primary.values().length],
              random.nextDouble(),
              random.nextDouble(),
              random.nextDouble(),
              random.nextDouble(),
              random.nextDouble(),
              random.nextDouble(),
              random.nextDouble(),
              i % 7 != 0,
              "");
      assertEquals(
          NormalizedUtility.evaluate(c, g, false).score(), NormalizedUtility.preview(c, g), 1e-12);
    }
  }

  @Test
  void environmentalDistressDoesNotMasqueradeAsInterestInAnotherAnimal() {
    var j = new com.google.gson.JsonObject();
    var f = new com.google.gson.JsonObject();
    f.addProperty("salinity", 0);
    j.add("factors", f);
    for (String name : List.of("INVESTIGATE", "DECK_WALK", "SEDIMENT_FILTER")) {
      var c =
          new NormalizedUtility.Candidate(
              name, "", Genome17.Primary.ENVIRONMENT, .6, .1, .01, 0, 0, 0, 0, true, "");
      assertEquals(c, LifeGoalRisk.environmental(c, j));
    }
  }
}
