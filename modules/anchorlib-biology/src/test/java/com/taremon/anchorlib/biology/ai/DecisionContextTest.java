package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.ai.BrainContractFixtures.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import java.util.*;
import org.junit.jupiter.api.Test;

class DecisionContextTest {
  @Test void revisionsScopeAndSimulationCycleAllInvalidateTheSharedSample() {
    var c = context(.5);
    assertTrue(c.validFor(ANCHOR, "test:sea", 100, c.versions()));
    assertFalse(c.validFor(null, "test:sea", 100, c.versions()));
    assertFalse(c.validFor(ANCHOR, "test:other", 100, c.versions()));
    assertFalse(c.validFor(ANCHOR, "test:sea", 101, c.versions()));
    for (var v : List.of(new DecisionContext.Versions(2,2,3),
        new DecisionContext.Versions(1,3,3), new DecisionContext.Versions(1,2,4)))
      assertFalse(c.validFor(ANCHOR, "test:sea", 100, v));
  }
  @Test void habitatRetainsValuesWithoutRetainingTheProducersMutableMap() {
    var source = new HashMap<String, Double>();source.put("oxygen", .8);
    var h = new DecisionContext.Habitat(.8, true, "", source);
    source.put("oxygen", .01);
    assertEquals(.8, h.factors().get("oxygen"));
    assertThrows(UnsupportedOperationException.class, () -> h.factors().clear());
    var missing = DecisionContext.Habitat.unavailable();
    assertFalse(missing.available());assertEquals("", missing.physicalGate());
  }
  @Test void mixedTimeSamplesAndInvalidRevisionsCannotMasqueradeAsOneContext() {
    var c = context(.5);
    var stale = new LearningFrame("REST", .4,.8,.9,.6,.2,.7,false,"",99,true);
    assertThrows(IllegalArgumentException.class, () -> new DecisionContext(c.anchorId(),c.dimensionId(),
        c.versions(),c.profile(),c.biology(),c.capabilities(),c.habitat(),stale,c.commitment()));
    assertThrows(IllegalArgumentException.class, () -> new DecisionContext.Versions(-1,0,0));
    assertThrows(IllegalArgumentException.class, () -> new DecisionContext.Habitat(.5,true,"",Map.of("oxygen",Double.NaN)));
    assertThrows(IllegalArgumentException.class, () -> new DecisionContext.Habitat(-.1,false,"",Map.of()));
  }
}
