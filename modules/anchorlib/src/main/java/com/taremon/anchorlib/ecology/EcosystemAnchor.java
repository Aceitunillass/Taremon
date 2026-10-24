package com.taremon.anchorlib.ecology;

import java.util.UUID;
import com.taremon.anchorlib.time.SimulationClock;

/** Configurable ecological region. The consumer owns its geometry and services. */
public class EcosystemAnchor {
  @FunctionalInterface
  public interface Region {
    boolean contains(double x, double y, double z);
  }

  public final UUID id;
  public final SimulationClock clock = new SimulationClock();
  public final ParticipantIndex participants = new ParticipantIndex();
  private final Region region;

  public EcosystemAnchor(UUID id, Region region) {
    this.id = id;
    this.region = region;
  }

  public boolean contains(double x, double y, double z) {
    return region.contains(x, y, z);
  }

  public boolean paused() {
    return clock.paused();
  }

  public void simulationRate(int halfTicks) {
    clock.rate(halfTicks);
  }
}
