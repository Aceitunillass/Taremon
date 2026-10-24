package com.taremon.shores.biology;

import net.minecraft.world.entity.Entity;
import com.taremon.shores.fauna.*;

/** Individual zooids are the animal counterpart of the existing zooplankton pool. */
public final class PlanktonPrey {
  public static boolean zooid(Entity e) {
    return e instanceof MetabolicBody n && n.morph().zooid() && e.isAlive() && !e.isRemoved();
  }

  public static boolean matches(Entity e) {
    return zooid(e) || OpalPrey.matches(e);
  }

  private PlanktonPrey() {}
}
