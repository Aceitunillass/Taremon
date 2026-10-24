package com.taremon.shores.entity;

import com.taremon.anchorlib.time.SimulationPlaybackClock;
import software.bernie.geckolib.animation.AnimationController;

/** GeckoLib 4.8.4 multiplies total elapsed time by speed. Integrate input instead to avoid rate-change jumps. */
final class SimulationAnimationController extends AnimationController<ArticulatedBody> {
  private final ArticulatedBody creature;
  private final com.taremon.anchorlib.time.SimulationPlaybackClock playback =
      new com.taremon.anchorlib.time.SimulationPlaybackClock();

  SimulationAnimationController(
      ArticulatedBody creature,
      String name,
      int transition,
      AnimationStateHandler<ArticulatedBody> handler) {
    super(creature, name, transition, handler);
    this.creature = creature;
  }

  @Override
  protected double adjustTick(double seek) {
    return super.adjustTick(playback.sample(seek, creature.simulationSpeed()));
  }
}
