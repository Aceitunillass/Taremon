package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;

public final class LocalSunBlock extends Block implements EntityBlock {
  public LocalSunBlock(BlockBehaviour.Properties properties) {
    super(properties);
  }

  @Override
  protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
    return 0;
  }

  @Override
  protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
    return true;
  }

  @Override
  protected RenderShape getRenderShape(BlockState state) {
    return RenderShape.INVISIBLE;
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new LocalSunBlockEntity(pos, state);
  }

  @Override
  public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
      Level level, BlockState state, BlockEntityType<T> type) {
    return !level.isClientSide
            && type
                == com.taremon.anchorlib.environmentmodule.EnvironmentContent.LOCAL_SUN_ENTITY.get()
        ? (l, p, s, be) -> ((LocalSunBlockEntity) be).refresh()
        : null;
  }

  @Override
  protected net.minecraft.world.InteractionResult useWithoutItem(
      BlockState state,
      Level level,
      BlockPos pos,
      net.minecraft.world.entity.player.Player player,
      net.minecraft.world.phys.BlockHitResult hit) {
    if (player instanceof net.minecraft.server.level.ServerPlayer server
        && level.getBlockEntity(pos) instanceof LocalSunBlockEntity sun) server.openMenu(sun, pos);
    return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
  }

  @Override
  public void setPlacedBy(
      Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
    if (level.getBlockEntity(pos) instanceof LocalSunBlockEntity sun) sun.initialize();
  }

  @Override
  protected void onRemove(
      BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
    if (!state.is(next.getBlock()) && level instanceof ServerLevel server) {
      if (level.getBlockEntity(pos) instanceof LocalSunBlockEntity sun)
        net.minecraft.world.Containers.dropContents(level, pos, sun.modules());
      LocalSunData.get(server).remove(pos.asLong());
    }
    super.onRemove(state, level, pos, next, moving);
  }
}
