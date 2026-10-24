package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;

/** Physical effectors for paid, carried-brood courtship. No species/class branching in the task. */
public interface BroodCarrier {
  AnimalMetabolism broodMetabolism();

  void broodMove(Vec3 destination);

  void broodStop();

  void broodPose(String pose);

  void broodReward();

  default void broodEmission() {}
}
