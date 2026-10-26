package com.taremon.shores.test;

import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.MetabolicBody;
import net.minecraft.world.entity.Entity;

/** QA-only manual periods must advance the same loaded-exposure clock as real entity ticks. */
final class ExecutionFixture {
  static void advance(Entity body, int ticks) {
    if (ticks < 0) throw new IllegalArgumentException("Negative fixture duration");
    String field = body instanceof ModularBody || body instanceof FlightBody ? "clock"
        : body instanceof MetabolicBody ? "simulation" : "simulationTime";
    var clock = (SimulationTime) Prerelease01GameTests.get(body, field);
    for (int i = 0; i < ticks; i++) clock.advance(2);
  }

  private ExecutionFixture() {}
}
