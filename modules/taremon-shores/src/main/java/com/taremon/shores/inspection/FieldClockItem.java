package com.taremon.shores.inspection;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Explicit, persisted Anchor link; remote viewing never loads its chunks. */
public final class FieldClockItem extends Item {
  public FieldClockItem() {
    super(new Item.Properties().stacksTo(1));
  }

  public static CompoundTag data(ItemStack stack) {
    return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
  }

  public static void bind(ItemStack stack, ServerLevel level, EcosystemData.Anchor a) {
    var t = data(stack);
    t.putUUID("ClockAnchor", a.id);
    t.putString("ClockDimension", level.dimension().location().toString());
    t.putLong("ClockPosition", a.pos.asLong());
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    sync(stack, level, a);
  }

  public static EcosystemData.Anchor anchor(ServerPlayer p) {
    for (var hand : InteractionHand.values()) {
      var stack = p.getItemInHand(hand);
      if (!(stack.getItem() instanceof FieldClockItem)) continue;
      var t = data(stack);
      if (t.hasUUID("ClockAnchor")
          && t.getString("ClockDimension")
              .equals(p.serverLevel().dimension().location().toString()))
        return EcosystemData.get(p.serverLevel()).anchors.get(t.getUUID("ClockAnchor"));
    }
    return null;
  }

  public static boolean linked(ServerPlayer p, UUID id) {
    var a = anchor(p);
    return a != null && a.id.equals(id);
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    if (!(context.getLevel() instanceof ServerLevel l)
        || !(context.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
    var a = EcosystemData.get(l).at(context.getClickedPos());
    if (a == null) return InteractionResult.PASS;
    bind(context.getItemInHand(), l, a);
    p.displayClientMessage(Component.literal("Field Clock linked to this Anchor"), true);
    if (!p.isShiftKeyDown()) InspectorNetwork.openRemote(p, false);
    return InteractionResult.CONSUME;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level l, Player user, InteractionHand hand) {
    var stack = user.getItemInHand(hand);
    if (user instanceof ServerPlayer p) {
      if (!data(stack).hasUUID("ClockAnchor"))
        for (var a : EcosystemData.get(p.serverLevel()).anchors.values())
          if (a.contains(p.getX(), p.getY(), p.getZ())) {
            bind(stack, p.serverLevel(), a);
            break;
          }
      if (anchor(p) == null)
        p.displayClientMessage(
            Component.literal(
                "Use this clock on an Anchor to link it. The link works in the same dimension."),
            true);
      else InspectorNetwork.openRemote(p, false);
    }
    return InteractionResultHolder.sidedSuccess(stack, l.isClientSide());
  }

  public static void requestWeather(ServerPlayer p) {
    if (anchor(p) != null) InspectorNetwork.openRemote(p, true);
    else
      p.displayClientMessage(Component.literal("Link the Field Clock to an Anchor first."), true);
  }

  @Override
  public void inventoryTick(
      ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
    if (!(level instanceof ServerLevel l) || l.getGameTime() % 20 != 0) return;
    var t = data(stack);
    if (!t.hasUUID("ClockAnchor")
        || !t.getString("ClockDimension").equals(l.dimension().location().toString())) return;
    var a = EcosystemData.get(l).anchors.get(t.getUUID("ClockAnchor"));
    if (a != null) sync(stack, l, a);
    else if (t.getBoolean("ClockReady")) {
      t.putBoolean("ClockReady", false);
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }
  }

  private static void sync(ItemStack stack, ServerLevel l, EcosystemData.Anchor a) {
    var t = data(stack);
    var s = a.solar() == null ? null : a.solar().state();
    t.putBoolean("ClockReady", s != null);
    if (s != null) {
      t.putDouble("ClockProgress", s.dayProgress());
      t.putDouble(
          "ClockDayFraction",
          a.solar().daily((long) Math.floor(s.simulationTicks() / s.dayLength())).dayFraction());
      t.putDouble("ClockSpeed", s.speed());
      t.putInt("ClockDayLength", s.dayLength());
      t.putLong("ClockWorldTick", l.getGameTime());
    }
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    tooltip.add(
        Component.literal(
            data(stack).hasUUID("ClockAnchor")
                ? "Linked Anchor · same dimension"
                : "Use on an Anchor to link"));
    tooltip.add(Component.literal("Right click: ecosystem inspector"));
    tooltip.add(Component.literal("Left click: weather & tides"));
    tooltip.add(Component.literal("Sneak + use on Anchor: change link"));
  }
}
