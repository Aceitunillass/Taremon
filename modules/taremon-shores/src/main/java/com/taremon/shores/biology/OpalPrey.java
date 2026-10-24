package com.taremon.shores.biology;

import net.minecraft.world.entity.Entity;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.ecology.*;

/** Actual existing opalescent translucent juvenile forms, not a blanket baby diet. */
public final class OpalPrey {
  public static boolean matches(Entity e) {
    if (e instanceof ModularBody c)
      return CnidarianAppearance.opal(
          c.visualAsset(), c.morph() == CnidarianMorph.JELLYFISH, c.baby());
    if (e instanceof MetabolicBody n)
      return n.baby()
          && (n.morph() == FaunaMorph.SHORE_CRAB
              || n.morph() == FaunaMorph.SEAHORSE
              || n.morph().zooid()
              || n.morph() == FaunaMorph.FORAGER_FISH
              || n.morph() == FaunaMorph.HAGFISH);
    return e instanceof ArticulatedBody c
        && c.babyVisual()
        && (c.morph() == ShoreMorph.SEA_SLUG || c.morph() == ShoreMorph.HERMIT_CRAB);
  }

  private OpalPrey() {}
}
