package com.taremon.shores;

import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class ShoreContent {
  public static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, TaremonShores.MOD_ID);
  public static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks(TaremonShores.MOD_ID);
  public static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(TaremonShores.MOD_ID);
  public static final DeferredBlock<BlackLightBarrierBlock> BLACK_LIGHT_BARRIER =
      BLOCKS.register(
          "black_light_barrier",
          () ->
              new BlackLightBarrierBlock(
                  BlockBehaviour.Properties.ofFullCopy(
                          net.minecraft.world.level.block.Blocks.BARRIER)
                      .mapColor(net.minecraft.world.level.material.MapColor.NONE)));
  public static final DeferredItem<BlockItem> BLACK_LIGHT_BARRIER_ITEM =
      ITEMS.registerSimpleBlockItem(BLACK_LIGHT_BARRIER);
  public static final DeferredBlock<EcosystemAnchorBlock> ANCHOR =
      BLOCKS.register(
          "ecosystem_anchor",
          () ->
              new EcosystemAnchorBlock(
                  BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0)));
  public static final DeferredBlock<com.taremon.anchorlib.environmentmodule.sky.LocalSunBlock>
      LOCAL_SUN = com.taremon.anchorlib.environmentmodule.EnvironmentContent.LOCAL_SUN;
  public static final DeferredItem<BlockItem> LOCAL_SUN_ITEM =
      com.taremon.anchorlib.environmentmodule.EnvironmentContent.LOCAL_SUN_ITEM;
  public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>>
      BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TaremonShores.MOD_ID);
  public static final DeferredHolder<
          net.minecraft.world.level.block.entity.BlockEntityType<?>,
          net.minecraft.world.level.block.entity.BlockEntityType<
              com.taremon.anchorlib.environmentmodule.sky.LocalSunBlockEntity>>
      LOCAL_SUN_ENTITY =
          com.taremon.anchorlib.environmentmodule.EnvironmentContent.LOCAL_SUN_ENTITY;
  public static final DeferredItem<Item> FAUNA_INSPECTOR =
      ITEMS.register("fauna_inspector", com.taremon.shores.biology.BiomassInspectorItem::new);
  public static final DeferredItem<BlockItem> ANCHOR_ITEM = ITEMS.registerSimpleBlockItem(ANCHOR);
  public static final net.neoforged.neoforge.registries.DeferredRegister<
          net.minecraft.core.particles.ParticleType<?>>
      PARTICLES =
          net.neoforged.neoforge.registries.DeferredRegister.create(
              net.minecraft.core.registries.Registries.PARTICLE_TYPE, TaremonShores.MOD_ID);
  public static final java.util.function.Supplier<net.minecraft.core.particles.SimpleParticleType>
      WHALE_SPOUT =
          PARTICLES.register(
              "whale_spout", () -> new net.minecraft.core.particles.SimpleParticleType(true) {});
  public static final DeferredItem<com.taremon.shores.inspection.FieldClockItem> FIELD_CLOCK =
      ITEMS.register("field_clock", com.taremon.shores.inspection.FieldClockItem::new);
  public static final DeferredHolder<EntityType<?>, EntityType<ShellEntity>> SHELL =
      ENTITIES.register(
          "shell",
          () ->
              EntityType.Builder.<ShellEntity>of(ShellEntity::new, MobCategory.MISC)
                  .sized(1.6f, 1.4f)
                  .clientTrackingRange(8)
                  .updateInterval(3)
                  .build("taremon_shores:shell"));
  public static final DeferredHolder<
          EntityType<?>, EntityType<com.taremon.shores.reef.ReefSymbiontEntity>>
      REEF_SYMBIONT =
          ENTITIES.register(
              "reef_symbiont",
              () ->
                  EntityType.Builder.<com.taremon.shores.reef.ReefSymbiontEntity>of(
                          com.taremon.shores.reef.ReefSymbiontEntity::new, MobCategory.MISC)
                      .sized(.18f, .18f)
                      .clientTrackingRange(8)
                      .updateInterval(1)
                      .build("taremon_shores:reef_symbiont"));
  public static final DeferredHolder<Item, Item> REEF_SYMBIONT_EGG =
      ITEMS.register(
          "reef_symbiont_spawn_egg",
          () -> new com.taremon.shores.reef.SymbiontSpawnItem(new Item.Properties()));
  public static final DeferredHolder<EntityType<?>, EntityType<ModularBody>> CNIDARIAN =
      ENTITIES.register(
          "cnidarian",
          () ->
              EntityType.Builder.<ModularBody>of(ModularBody::new, MobCategory.MISC)
                  .sized(.6f, .6f)
                  .clientTrackingRange(10)
                  .updateInterval(1)
                  .build("taremon_shores:cnidarian"));
  public static final DeferredItem<Item> BARNACLE_EGG =
      ITEMS.register(
          "barnacle_colony_spawn_egg",
          () -> new com.taremon.shores.biology.CnidarianSpawnItem(CnidarianMorph.BARNACLE_COLONY));
  public static final DeferredItem<Item>
      ANEMONE_EGG =
          ITEMS.register(
              "anemone_spawn_egg",
              () -> new com.taremon.shores.biology.CnidarianSpawnItem(CnidarianMorph.ANEMONE)),
      JELLYFISH_EGG =
          ITEMS.register(
              "jellyfish_spawn_egg",
              () -> new com.taremon.shores.biology.CnidarianSpawnItem(CnidarianMorph.JELLYFISH));
  public static final DeferredHolder<EntityType<?>, EntityType<PorousBody>> BORING_SPONGE =
      ENTITIES.register(
          "boring_sponge",
          () ->
              EntityType.Builder.<PorousBody>of(PorousBody::new, MobCategory.MISC)
                  .sized(.75f, .50f)
                  .clientTrackingRange(8)
                  .updateInterval(1)
                  .build("taremon_shores:boring_sponge"));
  public static final DeferredHolder<EntityType<?>, EntityType<EggClutchEntity>>
      GASTROPOD_EGG_MASS = eggType("gastropod_egg_mass"),
      HERMIT_EGG_CLUTCH = eggType("hermit_egg_clutch"),
      CHONKY_EGG_CLUTCH = eggType("chonky_egg_clutch");
  public static final DeferredHolder<EntityType<?>, EntityType<EggClutchEntity>> FAUNA_LARVA =
      eggType("fauna_larva");

  private static DeferredHolder<EntityType<?>, EntityType<EggClutchEntity>> eggType(String name) {
    return ENTITIES.register(
        name,
        () ->
            EntityType.Builder.<EggClutchEntity>of(EggClutchEntity::new, MobCategory.MISC)
                .sized(1.5f, .4f)
                .clientTrackingRange(8)
                .updateInterval(10)
                .build("taremon_shores:" + name));
  }

  public static final DeferredHolder<EntityType<?>, EntityType<CarcassEntity>> CARCASS =
      ENTITIES.register(
          "carcass",
          () ->
              EntityType.Builder.<CarcassEntity>of(CarcassEntity::new, MobCategory.MISC)
                  .sized(.6f, .2f)
                  .clientTrackingRange(8)
                  .updateInterval(3)
                  .build("taremon_shores:carcass"));
  public static final DeferredHolder<EntityType<?>, EntityType<FlightBody>> GULL =
      ENTITIES.register(
          "gull",
          () ->
              EntityType.Builder.<FlightBody>of(FlightBody::new, MobCategory.CREATURE)
                  .sized(.7f, .8f)
                  .clientTrackingRange(10)
                  .updateInterval(3)
                  .build("taremon_shores:gull"));
  public static final DeferredHolder<EntityType<?>, EntityType<GullNestEntity>> GULL_NEST =
      ENTITIES.register(
          "gull_nest",
          () ->
              EntityType.Builder.<GullNestEntity>of(GullNestEntity::new, MobCategory.MISC)
                  .sized(.8f, .2f)
                  .clientTrackingRange(8)
                  .updateInterval(10)
                  .build("taremon_shores:gull_nest"));
  public static final DeferredItem<Item> GULL_EGG =
      ITEMS.register(
          "gull_spawn_egg",
          () ->
              new com.taremon.shores.biology.GullSpawnEgg(
                  GULL, 0xEEF2EE, 0xE7B235, new Item.Properties()));
  public static final Map<ShoreMorph, DeferredHolder<EntityType<?>, EntityType<ArticulatedBody>>>
      CREATURES = new EnumMap<>(ShoreMorph.class);

  static {
    for (ShoreMorph m : ShoreMorph.values()) {
      String n = m.name().toLowerCase(Locale.ROOT);
      var t =
          ENTITIES.register(
              n,
              () ->
                  EntityType.Builder.<ArticulatedBody>of(
                          (type, l) -> new ArticulatedBody(type, l, m), MobCategory.WATER_CREATURE)
                      .sized(
                          m == ShoreMorph.TURBAN_SNAIL
                              ? .875f
                              : m == ShoreMorph.SEA_SLUG
                                  ? .75f
                                  : m == ShoreMorph.PRAWN
                                      ? .625f
                                      : m == ShoreMorph.MANTIS_SHRIMP
                                          ? 1.0f
                                          : m == ShoreMorph.CRAYFISH
                                              ? 1.0f
                                              : m == ShoreMorph.CHONKY_SHRIMP
                                                  ? .90f
                                                  : m == ShoreMorph.OYSTER
                                                      ? 1.15f
                                                      : m == ShoreMorph.CLAM
                                                              || m == ShoreMorph.MUSSEL
                                                              || m == ShoreMorph.RAZOR_LIMPET
                                                          ? .70f
                                                          : 1.00f,
                          m == ShoreMorph.TURBAN_SNAIL
                              ? .875f
                              : m == ShoreMorph.SEA_SLUG
                                  ? .3125f
                                  : m == ShoreMorph.PRAWN
                                      ? .4375f
                                      : m == ShoreMorph.MANTIS_SHRIMP
                                          ? .8125f
                                          : m == ShoreMorph.CRAYFISH
                                              ? .625f
                                              : m == ShoreMorph.CHONKY_SHRIMP
                                                  ? .80f
                                                  : m == ShoreMorph.MUSSEL
                                                      ? .95f
                                                      : m == ShoreMorph.RAZOR_LIMPET
                                                          ? .85f
                                                          : m == ShoreMorph.OYSTER ? .60f : .40f)
                      .clientTrackingRange(8)
                      .updateInterval(3)
                      .build("taremon_shores:" + n));
      CREATURES.put(m, t);
      ITEMS.register(
          n + "_spawn_egg",
          () ->
              new com.taremon.shores.biology.CoastalSpawnEgg(
                  t, 0xD5BC96, 0xA96D67, new Item.Properties()));
    }
  }

  public static final Map<
          com.taremon.shores.fauna.FaunaMorph,
          DeferredHolder<EntityType<?>, EntityType<com.taremon.shores.fauna.MetabolicBody>>>
      FAUNA = new EnumMap<>(com.taremon.shores.fauna.FaunaMorph.class);

  static {
    for (var m : com.taremon.shores.fauna.FaunaMorph.values()) {
      var t =
          ENTITIES.register(
              m.key(),
              () ->
                  EntityType.Builder.<com.taremon.shores.fauna.MetabolicBody>of(
                          (type, l) ->
                              m == com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM
                                  ? new com.taremon.shores.reef.ReefEchinodermEntity(type, l)
                                  : m == com.taremon.shores.fauna.FaunaMorph.SEAHORSE
                                      ? new com.taremon.shores.fauna.TailAnchoringBody(type, l)
                                      : m.pelagicForaging()
                                          ? new com.taremon.shores.fauna.ForagingBody(type, l, m)
                                          : new com.taremon.shores.fauna.BenthicBody(type, l, m),
                          MobCategory.WATER_CREATURE)
                      .sized(
                          m == com.taremon.shores.fauna.FaunaMorph.SEAHORSE ? .32f : .9f,
                          m == com.taremon.shores.fauna.FaunaMorph.SEAHORSE ? .70f : .35f)
                      .clientTrackingRange(8)
                      .updateInterval(3)
                      .build(m.id()));
      FAUNA.put(m, t);
      ITEMS.register(
          m.key() + "_spawn_egg",
          () ->
              m == com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM
                  ? new com.taremon.shores.reef.ReefSpawnItem(t, new Item.Properties())
                  : new com.taremon.shores.fauna.SafeFaunaSpawnEgg(
                      t, 0xB28753, 0xDCC288, new Item.Properties()));
    }
  }

  public static void register(IEventBus b) {
    PARTICLES.register(b);
    ENTITIES.addAlias(
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            TaremonShores.MOD_ID, "mollusk"),
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            TaremonShores.MOD_ID, "turban_snail"));
    ITEMS.addAlias(
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            TaremonShores.MOD_ID, "mollusk_spawn_egg"),
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            TaremonShores.MOD_ID, "turban_snail_spawn_egg"));
    for (String old :
        java.util.List.of(
            "oyster_shell",
            "razor_limpet_shell",
            "soft_gastropod_body",
            "hermit_crab_body",
            "bivalve_body")) {
      var legacy =
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(TaremonShores.MOD_ID, old);
      var air = net.minecraft.resources.ResourceLocation.withDefaultNamespace("air");
      BLOCKS.addAlias(legacy, air);
      ITEMS.addAlias(legacy, air);
    }
    for (String old : java.util.List.of("banded_dye_murex", "spiny_dye_murex", "dog_winkle")) {
      ENTITIES.addAlias(
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(TaremonShores.MOD_ID, old),
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
              TaremonShores.MOD_ID, "murex"));
      ITEMS.addAlias(
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
              TaremonShores.MOD_ID, old + "_spawn_egg"),
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
              TaremonShores.MOD_ID, "murex_spawn_egg"));
    }
    GeologicalContent.bootstrap();
    for (String kind :
        java.util.List.of(
            "phytoplankton",
            "zooplankton",
            "macroalgae",
            "coral",
            "detritus",
            "abiotic",
            "boring_sponge"))
      ITEMS.register(
          kind + "_spawn_egg", () -> new com.taremon.shores.biology.BiologySpawnItem(kind));
    for(var morph:com.taremon.shores.biology.AlgalMorph.values()) {
      String key="algae_"+morph.name().toLowerCase(java.util.Locale.ROOT);
      ITEMS.register(key+"_spawn_egg",()->new com.taremon.shores.biology.BiologySpawnItem(key));
    }
    com.taremon.shores.biology.BabySpawnItem.register();
    ShoreCreativeTab.register(b);
    ENTITIES.register(b);
    BLOCK_ENTITIES.register(b);
    BLOCKS.register(b);
    ITEMS.register(b);
  }
}
