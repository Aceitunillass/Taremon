package com.taremon.shores.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Decorative vent; heat uses the existing source tags, never a magma/bubble-column tick. */
public final class HydrothermalVentBlock extends Block {
  public static final int SMOKE_CHANCE = 18, BUBBLE_CHANCE = 100;
  public static final double SMOKE_RISE = .004;

  public HydrothermalVentBlock(Properties properties) {
    super(properties);
  }

  @Override
  public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
    BlockPos above = pos.above();
    if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) return;
    if (random.nextInt(SMOKE_CHANCE) == 0)
      level.addParticle(
          ParticleTypes.CAMPFIRE_COSY_SMOKE,
          pos.getX() + .3 + random.nextDouble() * .4,
          pos.getY() + 1.03,
          pos.getZ() + .3 + random.nextDouble() * .4,
          0,
          SMOKE_RISE,
          0);
    if (level.getFluidState(above).is(FluidTags.WATER) && random.nextInt(BUBBLE_CHANCE) == 0)
      level.addParticle(
          ParticleTypes.BUBBLE,
          pos.getX() + .35 + random.nextDouble() * .3,
          pos.getY() + 1.04,
          pos.getZ() + .35 + random.nextDouble() * .3,
          0,
          .003,
          0);
  }
}
