package com.taremon.anchorlib.biology.genetics;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class PopulationMerge0797Test {
  @Test void cachedMergesMatchReleasedAlgorithmAcrossMembershipChanges() {
    var random = new Random(797);
    var actual = new PopulationGenetics[12];
    var reference = new LegacyPopulationGenetics0795[12];
    for (int i = 0; i < actual.length; i++) {
      actual[i] = new PopulationGenetics(i);
      reference[i] = new LegacyPopulationGenetics0795(i);
    }
    for (int step = 0; step < 3000; step++) {
      int to = random.nextInt(actual.length), from = random.nextInt(actual.length);
      double fraction = step % 91 == 0 ? 1 : random.nextDouble() * .2;
      actual[to].mix(actual[from], fraction);
      reference[to].mix(reference[from], fraction);
      if (step % 13 == 0) {
        actual[to].grow(2.8, 23); reference[to].grow(2.8, 23);
      }
      if (step % 97 == 0) {
        var genome = Genome17.generate(random);
        actual[to].reset(genome); reference[to].reset(genome);
      }
      var a = actual[to].inspectionCohorts(); var b = reference[to].inspectionCohorts();
      assertEquals(b.size(), a.size(), "step " + step);
      for (int i = 0; i < a.size(); i++) {
        assertEquals(b.get(i).genome(), a.get(i).genome());
        assertEquals(b.get(i).profile(), a.get(i).profile());
        assertEquals(Double.doubleToLongBits(b.get(i).fraction()),
            Double.doubleToLongBits(a.get(i).fraction()));
      }
    }
  }
}
