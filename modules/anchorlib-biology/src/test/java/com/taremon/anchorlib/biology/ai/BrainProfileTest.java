package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class BrainProfileTest {
  @Test void canonicalInfluenceCurveIsNormalizedAcrossItsDomain() {
    for (int i = 0; i <= 1000; i++) {
      var w = new BrainProfile("test:animal", i / 1000., false).weights();
      assertEquals(1, w.instinctive() + w.deliberative() + w.subconscious(), 1e-14);
      assertTrue(w.instinctive() >= 0 && w.deliberative() >= 0 && w.subconscious() >= 0);
    }
    var low = new BrainProfile("test:animal", 0, false).weights();
    var high = new BrainProfile("test:animal", 1, false).weights();
    assertEquals(2 * low.subconscious(), high.subconscious());
    assertEquals(.65, low.instinctive());
    assertEquals(.5, high.deliberative());
  }

  @Test void invalidProfilesCannotSilentlyBecomeDefaults() {
    for (double c : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, -.001, 1.001})
      assertThrows(IllegalArgumentException.class, () -> new BrainProfile("test:animal", c, true));
    assertThrows(IllegalArgumentException.class, () -> new BrainProfile("bad id", .5, true));
  }
}
