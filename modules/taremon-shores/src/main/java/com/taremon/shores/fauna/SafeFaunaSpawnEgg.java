package com.taremon.shores.fauna;

import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import com.taremon.shores.biology.*;

/** Place the complete native body, not the small registry placeholder used by vanilla egg placement. */
public class SafeFaunaSpawnEgg extends DeferredSpawnEggItem {
  private final java.util.function.Supplier<? extends EntityType<? extends MetabolicBody>> factory;

  public SafeFaunaSpawnEgg(
      java.util.function.Supplier<? extends EntityType<? extends MetabolicBody>> type,
      int base,
      int spots,
      Item.Properties props) {
    super(type, base, spots, props);
    factory = type;
  }

  public boolean shoreCrabEgg() {
    return factory.get() == com.taremon.shores.ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get();
  }

  public boolean placeOnWhale(ServerLevel level, ForagingBody whale, ItemStack stack) {
    if (!shoreCrabEgg() || !whale.whale()) return false;
    var crab = (BenthicBody) factory.get().create(level);
    if (crab == null) return false;
    crab.ecosystemId = whale.anchorId();
    if (!crab.placeOnWhale(whale) || !ManualSpawnPlacement.add(level, crab)) return false;
    var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) crab.setCustomName(name);
    return true;
  }

  public static boolean place(ServerLevel l, MetabolicBody e, Vec3 origin, float yaw) {
    e.setYRot(yaw);
    for (double dy : new double[] {0, .125, .5, 1, 1.5, 2})
      for (var side :
          java.util.List.of(
              Vec3.ZERO,
              new Vec3(.625, 0, 0),
              new Vec3(-.625, 0, 0),
              new Vec3(0, 0, .625),
              new Vec3(0, 0, -.625))) {
        e.setPos(origin.add(side).add(0, dy, 0));
        e.refreshDimensions();
        if (ManualSpawnPlacement.add(l, e)) return true;
      }
    return false;
  }

  @Override
  public InteractionResult useOn(UseOnContext c) {
    if (!(c.getLevel() instanceof ServerLevel l)) return InteractionResult.SUCCESS;
    if (l.getBlockState(c.getClickedPos()).is(net.minecraft.world.level.block.Blocks.SPAWNER))
      return super.useOn(c);
    var egg = factory.get().create(l);
    if (egg == null) return InteractionResult.FAIL;
    var clicked = c.getClickedPos();
    egg.setYRot(c.getPlayer() == null ? 0 : c.getPlayer().getYRot());
    var at = ManualSpawnPlacement.onFace(egg, clicked, c.getClickedFace());
    if (!place(l, egg, at, c.getPlayer() == null ? 0 : c.getPlayer().getYRot()))
      return InteractionResult.FAIL;
    var name = c.getItemInHand().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) egg.setCustomName(name);
    if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild)
      c.getItemInHand().shrink(1);
    return InteractionResult.CONSUME;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(
      Level level, Player player, net.minecraft.world.InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (!(level instanceof ServerLevel l)) return InteractionResultHolder.success(stack);
    var waterAim = WaterEggPlacement.ahead(level, player);
    if (waterAim == null) waterAim = ManualSpawnPlacement.ahead(level, player);
    if (waterAim == null) return InteractionResultHolder.fail(stack);
    var egg = factory.get().create(l);
    if (egg == null || !place(l, egg, waterAim, player.getYRot()))
      return InteractionResultHolder.fail(stack);
    var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) egg.setCustomName(name);
    if (!player.getAbilities().instabuild) stack.shrink(1);
    return InteractionResultHolder.consume(stack);
  }
}
