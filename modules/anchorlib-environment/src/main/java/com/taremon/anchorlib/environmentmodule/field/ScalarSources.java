package com.taremon.anchorlib.environmentmodule.field;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

public final class ScalarSources {
  public static final TagKey<Fluid> MOISTURE_FLUID = fluid("moisture_source"),
      HEAT_FLUID = fluid("heat_source");
  public static final TagKey<Block> MOISTURE_BLOCK = block("moisture_source"),
      HEAT_BLOCK = block("heat_source"),
      COLD_BLOCK = block("cold_source"),
      SALINITY_BLOCK = block("salinity_source"),
      FRESHENING_BLOCK = block("freshening_source");

  private static TagKey<Fluid> fluid(String n) {
    return TagKey.create(
        Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "scalar_sources/" + n));
  }

  private static TagKey<Block> block(String n) {
    return TagKey.create(
        Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "scalar_sources/" + n));
  }

  private ScalarSources() {}

  private static double fluid(String trait, BlockState state, double fallback) {
    return SourceIntensities.get(
        trait,
        net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(
            state.getFluidState().getType()),
        fallback);
  }

  private static double block(String trait, BlockState state, double fallback) {
    return SourceIntensities.get(
        trait,
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()),
        fallback);
  }

  public static double moisture(BlockState s) {
    return s.getFluidState().is(MOISTURE_FLUID)
        ? fluid("moisture_source", s, 1)
        : s.is(MOISTURE_BLOCK) ? block("moisture_source", s, 1) : 0;
  }

  public static double heat(BlockState s) {
    return s.getFluidState().is(HEAT_FLUID)
        ? fluid("heat_source", s, 1)
        : s.is(HEAT_BLOCK)
            ? block("heat_source", s, s.is(Blocks.BASALT) || s.is(Blocks.SMOOTH_BASALT) ? .06 : .70)
            : 0;
  }

  public static double salinity(BlockState s) {
    return s.is(SALINITY_BLOCK) ? block("salinity_source", s, .5) : 0;
  }

  public static double freshening(BlockState s) {
    return s.is(FRESHENING_BLOCK) ? block("freshening_source", s, .5) : 0;
  }

  public static double cold(BlockState s) {
    return s.is(COLD_BLOCK) ? block("cold_source", s, .70) : 0;
  }
}
