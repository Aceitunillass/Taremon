package com.taremon.shores.biology;

import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.minecraft.world.entity.EntityType;
import com.taremon.shores.entity.ArticulatedBody;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResultHolder;

/** Manual fauna introduction in any loaded medium; full-body clearance remains mandatory. */
public final class CoastalSpawnEgg extends DeferredSpawnEggItem {
  private final java.util.function.Supplier<? extends EntityType<? extends ArticulatedBody>>
      factory;

  public CoastalSpawnEgg(
      java.util.function.Supplier<? extends EntityType<? extends ArticulatedBody>> type,
      int base,
      int spots,
      Item.Properties p) {
    super(type, base, spots, p);
    factory = type;
  }

  public static boolean place(
      ServerLevel level, ArticulatedBody e, net.minecraft.world.phys.Vec3 at, float yaw) {
    e.setYRot(yaw);
    e.setPos(at);
    e.refreshDimensions();
    return ManualSpawnPlacement.add(level, e);
  }

  @Override
  public net.minecraft.world.InteractionResult useOn(
      net.minecraft.world.item.context.UseOnContext c) {
    if (!(c.getLevel() instanceof ServerLevel level))
      return net.minecraft.world.InteractionResult.SUCCESS;
    var clicked = c.getClickedPos();
    if (level.getBlockState(clicked).is(net.minecraft.world.level.block.Blocks.SPAWNER))
      return super.useOn(c);
    var e = factory.get().create(level);
    if (e == null
        || !place(
            level,
            e,
            ManualSpawnPlacement.onFace(e, clicked, c.getClickedFace()),
            c.getPlayer() == null ? 0 : c.getPlayer().getYRot()))
      return net.minecraft.world.InteractionResult.FAIL;
    var name = c.getItemInHand().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) e.setCustomName(name);
    if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild)
      c.getItemInHand().shrink(1);
    return net.minecraft.world.InteractionResult.CONSUME;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(
      Level l, Player player, net.minecraft.world.InteractionHand hand) {
    var at = WaterEggPlacement.ahead(l, player);
    if (at == null) at = ManualSpawnPlacement.ahead(l, player);
    var stack = player.getItemInHand(hand);
    if (!(l instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
    var e = factory.get().create(l);
    if (at == null || e == null) return InteractionResultHolder.fail(stack);
    var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) e.setCustomName(name);
    if (!place(server, e, at, player.getYRot())) return InteractionResultHolder.fail(stack);
    if (!player.getAbilities().instabuild) stack.shrink(1);
    return InteractionResultHolder.consume(stack);
  }
}
