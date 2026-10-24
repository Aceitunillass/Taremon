package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

public final class EcosystemAnchorBlock extends Block implements SimpleWaterloggedBlock {
  public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

  public EcosystemAnchorBlock(BlockBehaviour.Properties p) {
    super(p);
    registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(WATERLOGGED);
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext c) {
    return defaultBlockState()
        .setValue(
            WATERLOGGED, c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER);
  }

  @Override
  protected FluidState getFluidState(BlockState s) {
    return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
  }

  @Override
  protected BlockState updateShape(
      BlockState s,
      Direction d,
      BlockState adjacent,
      LevelAccessor level,
      BlockPos pos,
      BlockPos other) {
    if (s.getValue(WATERLOGGED))
      level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
    return super.updateShape(s, d, adjacent, level, pos, other);
  }

  @Override
  protected RenderShape getRenderShape(BlockState s) {
    return RenderShape.INVISIBLE;
  }

  @Override
  public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity placer, ItemStack stack) {
    if (l instanceof ServerLevel sl
        && EcosystemData.get(sl).at(p) == null
        && EcosystemData.get(sl).add(p) == null) {
      l.removeBlock(p, false);
      if (placer instanceof Player player) {
        player.displayClientMessage(
            Component.literal(
                "Anchor rejected: complete-cell ecosystem volumes must not overlap (3x3x3 cells, 63 blocks high)."),
            false);
        if (!player.isCreative()) stack.grow(1);
      }
    }
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState s, Level l, BlockPos p, Player player, BlockHitResult hit) {
    if (player instanceof ServerPlayer sp && player.isCreative()) InspectorNetwork.open(sp, p);
    return InteractionResult.sidedSuccess(l.isClientSide);
  }

  @Override
  protected void onRemove(BlockState s, Level l, BlockPos p, BlockState next, boolean moving) {
    if (!s.is(next.getBlock()) && l instanceof ServerLevel sl) EcosystemData.get(sl).remove(sl, p);
    super.onRemove(s, l, p, next, moving);
  }
}
