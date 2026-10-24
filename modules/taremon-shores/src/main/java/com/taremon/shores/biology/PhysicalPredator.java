package com.taremon.shores.biology;

import net.minecraft.world.entity.Entity;

/** Actual paid tissue consumer; ecological semantics stay in Shores. */
public interface PhysicalPredator {
  boolean consuming(Entity prey);

  void ingestPreyTissue(double paidMass);
}
