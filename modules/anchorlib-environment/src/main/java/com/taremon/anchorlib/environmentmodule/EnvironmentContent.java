package com.taremon.anchorlib.environmentmodule;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;
import net.neoforged.bus.api.IEventBus;
import com.taremon.anchorlib.environmentmodule.sky.*;

public final class EnvironmentContent {
  // Legacy namespace is data compatibility, not a dependency on a content mod.
  public static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks("taremon_shores");
  public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("taremon_shores");
  public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
      DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "taremon_shores");
  public static final DeferredBlock<LocalSunBlock> LOCAL_SUN =
      BLOCKS.register(
          "local_sun",
          () ->
              new LocalSunBlock(
                  BlockBehaviour.Properties.of()
                      .noCollission()
                      .noOcclusion()
                      .forceSolidOff()
                      .strength(1)
                      .lightLevel(state -> 14)));
  public static final DeferredItem<BlockItem> LOCAL_SUN_ITEM =
      ITEMS.registerSimpleBlockItem(LOCAL_SUN);
  public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LocalSunBlockEntity>>
      LOCAL_SUN_ENTITY =
          BLOCK_ENTITIES.register(
              "local_sun",
              () ->
                  BlockEntityType.Builder.of(LocalSunBlockEntity::new, LOCAL_SUN.get())
                      .build(null));
  public static final DeferredRegister.Items MODULE_ITEMS =
      DeferredRegister.createItems("anchorlib_environment");
  public static final DeferredItem<Item> TIDAL_MOON =
      MODULE_ITEMS.registerSimpleItem("tidal_moon", new Item.Properties().stacksTo(1));
  public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
      DeferredRegister.create(Registries.MENU, "anchorlib_environment");
  public static final DeferredHolder<
          net.minecraft.world.inventory.MenuType<?>,
          net.minecraft.world.inventory.MenuType<
              com.taremon.anchorlib.environmentmodule.sky.OrbitalMenu>>
      ORBITAL_MENU =
          MENUS.register(
              "orbital",
              () ->
                  net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                      (id, inv, buf) ->
                          new com.taremon.anchorlib.environmentmodule.sky.OrbitalMenu(
                              id, inv, buf.readBlockPos())));

  public static void register(IEventBus bus) {
    BLOCKS.register(bus);
    ITEMS.register(bus);
    BLOCK_ENTITIES.register(bus);
    MODULE_ITEMS.register(bus);
    MENUS.register(bus);
  }
}
