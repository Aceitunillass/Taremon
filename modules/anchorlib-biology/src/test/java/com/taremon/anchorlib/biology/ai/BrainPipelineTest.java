package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.ai.BrainContractFixtures.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BrainPipelineTest {
  @Test void threeSystemsShareTheSameSampleAndModulationDoesNotRebuildIt() {
    var context = context(.5);
    var signals = InstinctSignals.NONE;
    var calls = new AtomicInteger();
    var pipeline = new BrainPipeline(c -> {assertSame(context,c);calls.incrementAndGet();return signals;},
        (c,s) -> {assertSame(context,c);assertSame(signals,s);calls.incrementAndGet();
          return List.of(proposal("REST",.5,0),proposal("EXPLORE",.5,0));},
        (c,s,p) -> {assertSame(context,c);assertSame(signals,s);calls.incrementAndGet();
          return p.action().action().equals("EXPLORE") ? .8 : -.8;});
    assertEquals("EXPLORE",pipeline.decide(context,POLICY).selection().chosen().proposal().action());
    assertEquals(4,calls.get());
  }
  @Test void aLegitimateMinimalAdapterDoesNotInventActionsOrMemory() {
    var pipeline = new BrainPipeline(c -> InstinctSignals.NONE,(c,s) -> List.of(),
        BrainPipeline.BehaviorModulator.NONE);
    assertEquals(ActionArbiter.Status.NO_FEASIBLE_ACTION,pipeline.decide(context(0),POLICY).status());
  }
}
