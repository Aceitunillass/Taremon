package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.entity.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.*;
import net.minecraft.world.phys.Vec3;
import java.util.function.Function;

/** Explicit juvenile introduction; never replaces the adult entity's vanilla egg mapping. */
public final class BabySpawnItem extends Item {
  private final Function<ServerLevel, ? extends Entity> factory;

  public BabySpawnItem(Function<ServerLevel, ? extends Entity> factory) {
    super(new Item.Properties());
    this.factory = factory;
  }

  public Entity createBaby(ServerLevel level) {
    var entity = factory.apply(level);
    if (entity != null) entity.refreshDimensions();
    return entity;
  }

  private boolean place(
      ServerLevel level,
      Entity entity,
      Vec3 at,
      float yaw,
      ItemStack stack,
      net.minecraft.world.entity.player.Player player) {
    entity.setYRot(yaw);
    entity.setPos(at);
    entity.refreshDimensions();
    if (!ManualSpawnPlacement.add(level, entity)) return false;
    var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    if (name != null) entity.setCustomName(name);
    if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
    return true;
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
    var baby = createBaby(level);
    if (baby == null) return InteractionResult.FAIL;
    return place(
            level,
            baby,
            ManualSpawnPlacement.onFace(baby, context.getClickedPos(), context.getClickedFace()),
            context.getPlayer() == null ? 0 : context.getPlayer().getYRot(),
            context.getItemInHand(),
            context.getPlayer())
        ? InteractionResult.CONSUME
        : InteractionResult.FAIL;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(
      net.minecraft.world.level.Level level,
      net.minecraft.world.entity.player.Player player,
      InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
    var at = WaterEggPlacement.ahead(level, player);
    if (at == null) at = ManualSpawnPlacement.ahead(level, player);
    if (at == null) return InteractionResultHolder.fail(stack);
    var baby = createBaby(server);
    return baby != null && place(server, baby, at, player.getYRot(), stack, player)
        ? InteractionResultHolder.consume(stack)
        : InteractionResultHolder.fail(stack);
  }

  public static void register() {
    for (var morph : com.taremon.shores.ecology.ShoreMorph.values())
      com.taremon.shores.ShoreContent.ITEMS.register(
          "baby_" + morph.name().toLowerCase(java.util.Locale.ROOT) + "_spawn_egg",
          () ->
              new BabySpawnItem(
                  level -> {
                    var e =
                        com.taremon.shores.ShoreContent.CREATURES.get(morph).get().create(level);
                    if (e != null) e.born(Genome17.baseline(), null, .08);
                    return e;
                  }));
    for (var morph : com.taremon.shores.fauna.FaunaMorph.values())
      com.taremon.shores.ShoreContent.ITEMS.register(
          "baby_" + morph.key() + "_spawn_egg",
          () ->
              new BabySpawnItem(
                  level -> {
                    var e = com.taremon.shores.ShoreContent.FAUNA.get(morph).get().create(level);
                    if (e != null) e.born(Genome17.baseline(), null, null, .08);
                    return e;
                  }));
    com.taremon.shores.ShoreContent.ITEMS.register(
        "baby_gull_spawn_egg",
        () ->
            new BabySpawnItem(
                level -> {
                  var e = com.taremon.shores.ShoreContent.GULL.get().create(level);
                  if (e != null) e.newborn(null, null, null, null, Genome17.baseline(), .08);
                  return e;
                }));
    for (var morph : com.taremon.shores.ecology.CnidarianMorph.values())
      com.taremon.shores.ShoreContent.ITEMS.register(
          "baby_"
              + switch (morph) {
                case ANEMONE -> "anemone";
                case JELLYFISH -> "jellyfish";
                case BARNACLE_COLONY -> "barnacle_colony";
              }
              + "_spawn_egg",
          () ->
              new BabySpawnItem(
                  level -> {
                    var e = com.taremon.shores.ShoreContent.CNIDARIAN.get().create(level);
                    if (e != null) {
                      e.initialize(null, morph, false);
                      e.born(.08, morph);
                      e.refreshVisualState();
                    }
                    return e;
                  }));
    com.taremon.shores.ShoreContent.ITEMS.register(
        "baby_boring_sponge_spawn_egg",
        () ->
            new BabySpawnItem(
                level -> {
                  var e = com.taremon.shores.ShoreContent.BORING_SPONGE.get().create(level);
                  if (e != null) {
                    e.cycle.newborn(.08);
                    e.syncLifeMode();
                  }
                  return e;
                }));
  }
}
