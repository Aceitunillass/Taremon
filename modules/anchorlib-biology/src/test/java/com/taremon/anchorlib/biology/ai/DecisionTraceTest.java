package com.taremon.anchorlib.biology.ai;

import com.google.gson.JsonObject;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionTraceTest {
  private NormalizedUtility.Candidate candidate(String action, double benefit) {
    return new NormalizedUtility.Candidate(action, "cell:3", Genome17.Primary.RESOURCE,
        benefit, 1, .01, .1, 0, 0, 0, true, "");
  }

  @Test void deferredPropertiesPreserveOrderAndMaterializeExactlyOnce() {
    var calls = new AtomicInteger();
    var t = new DecisionTrace(() -> { calls.incrementAndGet(); return new JsonObject(); });
    t.addProperty("value", 1); t.addProperty("value", 2); t.addProperty("valid", true);
    assertFalse(t.materialized()); assertEquals(0, calls.get());
    var json = t.json(); assertEquals(2, json.get("value").getAsInt());
    assertTrue(json.get("valid").getAsBoolean()); assertSame(json, t.json());
    t.addProperty("value", 3); assertEquals(3, t.json().get("value").getAsInt());
    assertEquals(1, calls.get());
  }

  @Test void registryAndPreflightDoNotConstructCandidateJsonAndInspectorDoesNotResample() {
    var o = new DecisionCaptureIntegrationTest.Organism();
    var registry = new IntentRegistry<List<NormalizedUtility.Candidate>>()
        .withBrainContext((body, inputs) -> new DecisionScope(body.anchorId(), "fixture:sea", 7,
            new BrainProfile(body.morph().id(), .5, true), InstinctSignals.NONE))
        .register("fixture", (body, supplied) -> supplied);
    var d = registry.decide(o, List.of(candidate("FEED", 1), candidate("FORAGE", .5)));
    assertNotNull(d.chosen());
    assertNotNull(registry.execute(o, d, c -> "READY", c -> true));
    assertTrue(d.evaluations().stream().noneMatch(e -> e.diagnostics().materialized()));
    var reads = Map.copyOf(o.reads); long sampleTime = o.now;
    o.now += 100; o.state.decisions += 100; o.hunger = 1;
    var debug = d.debug(); assertEquals(reads, o.reads);
    for (int i = 0; i < debug.size(); i++) {
      var json = debug.get(i).getAsJsonObject(); var e = d.evaluations().get(i);
      assertEquals(e.score(), json.get("score").getAsDouble());
      assertEquals(e.eligible(), json.get("eligible").getAsBoolean());
      assertEquals(sampleTime, json.get("simulationTime").getAsLong());
      assertEquals(1, json.get("captureRevision").getAsLong());
    }
    assertEquals("READY", d.chosen().trace().get("preflight").getAsString());
    assertEquals(debug, d.debug()); assertEquals(reads, o.reads);
  }

  @Test void numericLegacySelectionDoesNotReadDiagnosticJson() {
    var o = new DecisionCaptureIntegrationTest.Organism();
    var registry = new IntentRegistry<List<NormalizedUtility.Candidate>>()
        .register("fixture", (body, supplied) -> supplied);
    var d = registry.decide(o, List.of(candidate("FEED", 1), candidate("FORAGE", .5)));
    assertNotNull(d.chosen());
    assertTrue(d.evaluations().stream().noneMatch(e -> e.diagnostics().materialized()));
    for (var e : d.evaluations()) {
      var json = e.trace();
      assertEquals(e.scores().biological(), json.get("baseBiologicalScore").getAsDouble());
      assertEquals(e.scores().psychological(), json.get("psychDelta").getAsDouble());
      assertEquals(e.scores().jitter(), json.get("ambientJitter").getAsDouble());
      assertEquals(e.score(), json.get("finalScore").getAsDouble());
    }
  }
}
