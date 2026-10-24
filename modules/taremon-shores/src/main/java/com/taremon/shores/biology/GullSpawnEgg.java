package com.taremon.shores.biology;

import com.taremon.shores.entity.FlightBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

public final class GullSpawnEgg extends DeferredSpawnEggItem {
  private final java.util.function.Supplier<? extends EntityType<? extends FlightBody>> factory;

  public GullSpawnEgg(
      java.util.function.Supplier<? extends EntityType<? extends FlightBody>> factory,
      int base,
      int spots,
      Properties properties) {
    super(factory, base, spots, properties);
    this.factory = factory;
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
    if (level
        .getBlockState(context.getClickedPos())
        .is(net.minecraft.world.level.block.Blocks.SPAWNER)) return super.useOn(context);
    var entity = factory.get().create(level);
    if (entity == null) return InteractionResult.FAIL;
    entity.setYRot(context.getPlayer() == null ? 0 : context.getPlayer().getYRot());
    entity.setPos(
        ManualSpawnPlacement.onFace(entity, context.getClickedPos(), context.getClickedFace()));
    var name = context.getItemInHand().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) entity.setCustomName(name);
    if (!ManualSpawnPlacement.add(level, entity)) return InteractionResult.FAIL;
    if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild)
      context.getItemInHand().shrink(1);
    return InteractionResult.CONSUME;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (!(world instanceof ServerLevel level)) return InteractionResultHolder.success(stack);
    var at = ManualSpawnPlacement.ahead(world, player);
    var entity = factory.get().create(level);
    if (at == null || entity == null) return InteractionResultHolder.fail(stack);
    entity.setYRot(player.getYRot());
    entity.setPos(at);
    var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) entity.setCustomName(name);
    if (!ManualSpawnPlacement.add(level, entity)) return InteractionResultHolder.fail(stack);
    if (!player.getAbilities().instabuild) stack.shrink(1);
    return InteractionResultHolder.consume(stack);
  }
}
