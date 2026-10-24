package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import com.taremon.anchorlib.environmentmodule.EnvironmentContent;

public final class OrbitalMenu extends AbstractContainerMenu {
  private final Container modules;
  private BlockPos sunPos;
  private final DataSlot origin = DataSlot.standalone();

  public int basinOrigin() {
    return origin.get();
  }

  public OrbitalMenu(int id, Inventory inv, BlockPos pos) {
    this(
        id,
        inv,
        inv.player.level().getBlockEntity(pos) instanceof LocalSunBlockEntity s
            ? s.modules()
            : new SimpleContainer(1));
    sunPos = pos;
    if (inv.player.level() instanceof net.minecraft.server.level.ServerLevel l)
      origin.set(LocalSunData.get(l).orbital(pos.asLong()).basinOrigin);
  }

  public OrbitalMenu(int id, Inventory inv, Container container) {
    super(EnvironmentContent.ORBITAL_MENU.get(), id);
    modules = container;
    addDataSlot(origin);
    addSlot(
        new Slot(container, 0, 80, 35) {
          public boolean mayPlace(ItemStack stack) {
            return stack.is(EnvironmentContent.TIDAL_MOON.get());
          }

          public int getMaxStackSize() {
            return 1;
          }
        });
    for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 82));
  }

  public boolean clickMenuButton(Player player, int id) {
    if (id != 0
        || sunPos == null
        || !stillValid(player)
        || player.distanceToSqr(sunPos.getX() + .5, sunPos.getY() + .5, sunPos.getZ() + .5) > 64)
      return false;
    if (player.level() instanceof net.minecraft.server.level.ServerLevel l) {
      int value = (origin.get() + 1) % 3;
      LocalSunData.get(l).basinOrigin(sunPos.asLong(), value);
      origin.set(value);
      broadcastChanges();
      return true;
    }
    return false;
  }

  public boolean stillValid(Player player) {
    return modules.stillValid(player);
  }

  public ItemStack quickMoveStack(Player player, int i) {
    var slot = slots.get(i);
    if (!slot.hasItem()) return ItemStack.EMPTY;
    var stack = slot.getItem();
    var before = stack.copy();
    if (i == 0) {
      if (!moveItemStackTo(stack, 1, 10, true)) return ItemStack.EMPTY;
    } else if (!stack.is(EnvironmentContent.TIDAL_MOON.get())
        || !moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
    if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
    else slot.setChanged();
    return before;
  }
}
