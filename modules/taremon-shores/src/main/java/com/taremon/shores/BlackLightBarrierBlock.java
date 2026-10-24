package com.taremon.shores;

import com.mojang.serialization.MapCodec;
import com.taremon.anchorlib.environmentmodule.field.LightBarrier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Barrier collision, no waterlogging, invisible rendering, full native light opacity. */
public final class BlackLightBarrierBlock extends Block implements LightBarrier {
  public static final MapCodec<BlackLightBarrierBlock> CODEC =
      simpleCodec(BlackLightBarrierBlock::new);

  public BlackLightBarrierBlock(BlockBehaviour.Properties properties) {
    super(properties);
  }

  @Override
  public MapCodec<BlackLightBarrierBlock> codec() {
    return CODEC;
  }

  @Override
  protected RenderShape getRenderShape(BlockState state) {
    return RenderShape.INVISIBLE;
  }

  @Override
  protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
    return 15;
  }

  @Override
  protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
    return false;
  }

  @Override
  protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
    return 1;
  }

  @Override
  public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
    for (var player : level.players())
      if (player.isLocalPlayer()
          && (player.getMainHandItem().is(asItem()) || player.getOffhandItem().is(asItem()))) {
        level.addParticle(
            new BlockParticleOption(ParticleTypes.BLOCK_MARKER, state),
            pos.getX() + .5,
            pos.getY() + .5,
            pos.getZ() + .5,
            0,
            0,
            0);
        break;
      }
  }
}
