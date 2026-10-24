package com.taremon.anchorlib.environmentmodule.field;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class SubstrateLookup {
  private static final SubstrateTraits[] TRAITS = SubstrateTraits.values();
  private static final java.util.List<TagKey<Block>> TAGS =
      java.util.Arrays.stream(TRAITS)
          .map(
              t ->
                  TagKey.create(
                      Registries.BLOCK,
                      ResourceLocation.fromNamespaceAndPath(
                          "anchorlib_environment",
                          "substrate/" + t.name().toLowerCase(java.util.Locale.ROOT))))
          .toList();

  private SubstrateLookup() {}

  public static long mask(BlockState state) {
    if (state.isAir()) return 0;
    long result = 0;
    for (int i = 0; i < TRAITS.length; i++) if (state.is(TAGS.get(i))) result |= TRAITS[i].bit;
    return result;
  }
}
