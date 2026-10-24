package com.taremon.anchorlib.biology.organism;

/** Common organism representation: individuals, colonies and cellular collectives.
 * Representation tags do not require a Minecraft Entity, navigation, or an animal brain.
 * Morph/Guild identity and existing physiological attributes remain owned by their registries. */
public interface Creature {
  com.taremon.anchorlib.identity.Morph morph();

  CreatureCapabilities capabilities();

  default boolean has(com.taremon.anchorlib.identity.EcologicalCapability capability) {
    return (capabilities().bits() & capability.mask()) != 0;
  }
}
