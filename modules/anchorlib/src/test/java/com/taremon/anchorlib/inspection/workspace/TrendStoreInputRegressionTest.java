package com.taremon.anchorlib.inspection.workspace;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class TrendStoreInputRegressionTest {
  @Test
  void oneMissingMetricCannotDiscardValidSamplesOrCrashTheInspector() {
    var input = new LinkedHashMap<String, Double>();
    input.put("temperature", .4);
    input.put("missing", null);
    input.put(null, .8);
    input.put("invalid", Double.NaN);
    var store = new TrendStore();
    assertDoesNotThrow(() -> store.sample(100, input));
    assertEquals(Map.of("temperature", .4), store.window(100, 0, 10).getFirst().values());
    var restored = new TrendStore();
    restored.load(store.save());
    assertEquals(store.window(100, 0, 10), restored.window(100, 0, 10));
  }

  @Test
  void finiteExtremeMetricsNeverProduceNaNOrCollapsedRanges() {
    assertEquals(
        List.of(0., .5, 1.),
        TrendStore.normalize(List.of(-Double.MAX_VALUE, 0., Double.MAX_VALUE)));
    assertTrue(
        TrendStore.normalize(List.of(-Double.MAX_VALUE, 1., Double.MAX_VALUE)).stream()
            .allMatch(Double::isFinite));
  }

  @Test
  void ordinaryNormalizationAndImmutabilityRemainExact() {
    assertEquals(List.of(0., 1. / 3, 1.), TrendStore.normalize(List.of(-2., 0., 4.)));
    assertEquals(List.of(.5, .5), TrendStore.normalize(List.of(-0., 0.)));
    assertEquals(List.of(), TrendStore.normalize(List.of()));
    assertThrows(
        UnsupportedOperationException.class, () -> TrendStore.normalize(List.of(0., 1.)).add(2.));
  }
}
