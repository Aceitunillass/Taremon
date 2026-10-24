package com.taremon.shores.biology;

import java.util.List;
import net.minecraft.world.phys.AABB;

/** Rigid components of a modular organism; empty space between modules is traversable. */
public interface CompoundCollisionBody {
  List<AABB> rigidCollisionBoxes();
}
