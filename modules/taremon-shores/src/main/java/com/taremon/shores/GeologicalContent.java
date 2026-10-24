package com.taremon.shores;

import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;
import java.util.*;

/** Material declarations are Shores semantics; tags and strengths are data-driven. */
public final class GeologicalContent {
  public record Material(
      String id, int traits, DeferredBlock<Block> block, DeferredBlock<SlabBlock> slab) {}

  public static final List<Material> MATERIALS = new ArrayList<>();

  private static void add(String id, Block base, int traits) {
    var block =
        ShoreContent.BLOCKS.register(
            id, () -> new Block(BlockBehaviour.Properties.ofFullCopy(base)));
    var slab =
        ShoreContent.BLOCKS.register(
            id + "_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(base)));
    ShoreContent.ITEMS.registerSimpleBlockItem(block);
    ShoreContent.ITEMS.registerSimpleBlockItem(slab);
    MATERIALS.add(new Material(id, traits, block, slab));
  }

  public static final DeferredBlock<com.taremon.shores.block.HydrothermalVentBlock>
      HYDROTHERMAL_VENT =
          ShoreContent.BLOCKS.register(
              "hydrothermal_vent",
              () ->
                  new com.taremon.shores.block.HydrothermalVentBlock(
                      BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT)
                          .strength(2)
                          .lightLevel(state -> 3)));
  public static final DeferredBlock<Block> SULFUROUS_STONE =
      ShoreContent.BLOCKS.register(
          "sulfurous_stone",
          () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT).strength(2)));
  public static final DeferredBlock<Block> ABYSSAL_STONE =
      ShoreContent.BLOCKS.register(
          "abyssal_stone",
          () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT).strength(2)));
  public static final Map<String, DeferredBlock<Block>> MINERAL_ROCKS = new LinkedHashMap<>();

  private static void mineral(String id) {
    var block =
        ShoreContent.BLOCKS.register(
            id,
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).strength(2.5f, 6)));
    ShoreContent.ITEMS.registerSimpleBlockItem(block);
    MINERAL_ROCKS.put(id, block);
  }

  public static void bootstrap() {}

  static {
    ShoreContent.ITEMS.registerSimpleBlockItem(HYDROTHERMAL_VENT);
    ShoreContent.ITEMS.registerSimpleBlockItem(SULFUROUS_STONE);
    ShoreContent.ITEMS.registerSimpleBlockItem(ABYSSAL_STONE);
    for (String id :
        List.of(
            "limestone_rock",
            "shale_rock",
            "quartz_sandstone",
            "basalt_rock",
            "native_sulfur_limestone",
            "pyritic_shale",
            "hematitic_sandstone",
            "magnetite_basalt",
            "native_copper_basalt",
            "malachite_limestone",
            "phosphatic_limestone")) mineral(id);
    add("halite", Blocks.AMETHYST_BLOCK, 4);
    add("gypsum", Blocks.CALCITE, 4);
    add("cryosediment", Blocks.PACKED_MUD, 4);
    add("hydrothermal_basalt", Blocks.BASALT, 12);
    add("active_hydrothermal_scoria", Blocks.NETHERRACK, 28);
    add("travertine", Blocks.END_STONE, 52);
    add("coquina", Blocks.SANDSTONE, 116);
    add("diatomite", Blocks.CALCITE, 84);
    add("carbonate_sand", Blocks.SAND, 33);
    add("shell_sand", Blocks.SAND, 97);
    add("pumice_sand", Blocks.SAND, 17);
    add("pumice_gravel", Blocks.GRAVEL, 25);
    add("shell_hash", Blocks.GRAVEL, 105);
    add("marl", Blocks.CLAY, 34);
    add("organic_marsh_mud", Blocks.MUD, 66);
    add("calcareous_ooze", Blocks.CLAY, 98);
    add("sandy_mud", Blocks.MUD, 3);
    add("fossiliferous_limestone", Blocks.STONE, 108);
    for (var skin : GeologicalReskins.SKINS)
      add(
          skin.id(),
          net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
              net.minecraft.resources.ResourceLocation.withDefaultNamespace(skin.base())),
          skin.traits());
  }
}
