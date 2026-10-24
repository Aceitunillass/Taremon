package com.taremon.shores;

import net.minecraft.core.registries.*;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.*;
import net.neoforged.bus.api.IEventBus;
import java.util.*;

public final class ShoreCreativeTab {
  private static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TaremonShores.MOD_ID);
  public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SHORES =
      TABS.register(
          "shores",
          () ->
              CreativeModeTab.builder()
                  .title(Component.translatable("itemGroup.taremon_shores"))
                  .icon(() -> new ItemStack(ShoreContent.ANCHOR_ITEM.get()))
                  .displayItems((parameters, output) -> items().forEach(output::accept))
                  .build());

  private static int order(Item item) {
    String s = BuiltInRegistries.ITEM.getKey(item).getPath();
    if (s.equals("ecosystem_anchor") || s.equals("fauna_inspector") || s.equals("field_clock"))
      return 0;
    if (s.endsWith("_spawn_egg"))
      return item instanceof com.taremon.shores.biology.BiologySpawnItem ? 2 : 1;
    if (s.contains("shell") || s.contains("murex") || s.equals("sea_urchin")) return 3;
    if (s.equals("hydrothermal_vent") || s.equals("sulfurous_stone") || s.equals("abyssal_stone"))
      return 4;
    if (GeologicalContent.MINERAL_ROCKS.containsKey(s)) return 4;
    if (GeologicalContent.MATERIALS.stream().anyMatch(m -> m.id().equals(s))) return 4;
    if (s.endsWith("_slab")) return 5;
    return 6;
  }

  public static List<Item> items() {
    return BuiltInRegistries.ITEM.stream()
        .filter(i -> !com.taremon.shores.compat.RetiredContent.isRetired(i))
        .filter(
            i ->
                BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(TaremonShores.MOD_ID)
                    || i
                        == com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON
                            .get())
        .sorted(
            Comparator.comparingInt(ShoreCreativeTab::order)
                .thenComparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()))
        .toList();
  }

  public static void register(IEventBus bus) {
    TABS.register(bus);
  }
}
