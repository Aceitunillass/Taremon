package com.taremon.shores.biology;

import com.taremon.shores.ecology.*;
import com.taremon.shores.ShoreContent;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.*;

/** One EntityType, distinct morph introduction items. A clicked shell is a physical attachment. */
public final class CnidarianSpawnItem extends Item {
  public final CnidarianMorph morph;

  public CnidarianSpawnItem(CnidarianMorph m) {
    super(new Item.Properties());
    morph = m;
  }

  public static boolean spawn(
      ServerLevel l, BlockPos support, Direction face, CnidarianMorph morph) {
    if (morph == CnidarianMorph.BARNACLE_COLONY)
      return SettlementFilterFeeding.introduce(l, support, face);
    var p = support.relative(face);
    if (morph == CnidarianMorph.JELLYFISH)
      return spawnJelly(
          l,
          net.minecraft.world.phys.Vec3.atCenterOf(
              l.getFluidState(support).is(net.minecraft.tags.FluidTags.WATER) ? support : p));
    var a = BiologySpawnItem.anchor(l, p);
    if (a == null || !l.hasChunkAt(p) || !l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER))
      return false;
    if (morph == CnidarianMorph.ANEMONE
        && (face != Direction.UP
            || CnidarianHabitat.support(
                    morph,
                    com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                        l.getBlockState(support)))
                <= 0)) return false;
    var e = ShoreContent.CNIDARIAN.get().create(l);
    if (e == null) return false;
    e.setPos(
        p.getX() + .5,
        morph == CnidarianMorph.ANEMONE
            ? support.getY()
                + l.getBlockState(support).getCollisionShape(l, support).max(Direction.Axis.Y)
                + .002
            : p.getY() + .5,
        p.getZ() + .5);
    e.initialize(a, morph, true);
    if (morph == CnidarianMorph.ANEMONE) {
      e.attachment().substrate(support.asLong());
      long mask =
          com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
              l.getBlockState(support));
      e.cycle.attachmentMode =
          (mask
                      & (com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR.bit
                          | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY
                              .bit))
                  != 0
              ? ModularFeeding.AttachmentMode.SEDIMENT_STOLON
              : ModularFeeding.AttachmentMode.HARD_PEDAL;
    }
    e.cycle.buildRoots(e, l);
    e.refreshVisualState();
    if (!l.noCollision(e.getBoundingBox()) || !CnidarianSpace.freeEntity(l, e)) {
      if (a != null) a.participants.remove(e.getUUID());
      return false;
    }
    boolean ok = l.addFreshEntity(e);
    if (!ok) if (a != null) a.participants.remove(e.getUUID());
    if (ok) EcosystemData.get(l).setDirty();
    return ok;
  }

  public static boolean spawnJelly(ServerLevel l, net.minecraft.world.phys.Vec3 at) {
    var a = BiologySpawnItem.anchor(l, BlockPos.containing(at));
    if (!l.hasChunkAt(BlockPos.containing(at))) return false;
    var e = ShoreContent.CNIDARIAN.get().create(l);
    if (e == null) return false;
    e.setPos(at);
    e.initialize(a, CnidarianMorph.JELLYFISH, true);
    var box = e.getBoundingBox();
    boolean loaded =
        l.hasChunksAt(
            BlockPos.containing(box.minX, box.minY, box.minZ),
            BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    if (!loaded
        || !l.noCollision(e, box)
        || !l.getEntities(
                e, box, v -> v instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism)
            .isEmpty()) {
      if (a != null) a.participants.remove(e.getUUID());
      return false;
    }
    if (!l.addFreshEntity(e)) {
      if (a != null) a.participants.remove(e.getUUID());
      return false;
    }
    EcosystemData.get(l).setDirty();
    return true;
  }

  @Override
  public net.minecraft.world.InteractionResultHolder<ItemStack> use(
      net.minecraft.world.level.Level l,
      net.minecraft.world.entity.player.Player player,
      net.minecraft.world.InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (!player.isCreative()) return net.minecraft.world.InteractionResultHolder.pass(stack);
    if (l.isClientSide) return net.minecraft.world.InteractionResultHolder.success(stack);
    var at = WaterEggPlacement.ahead(l, player);
    if (at == null) at = ManualSpawnPlacement.ahead(l, player);
    if (at == null) return net.minecraft.world.InteractionResultHolder.fail(stack);
    return introduceAnywhere((ServerLevel) l, at, morph)
        ? net.minecraft.world.InteractionResultHolder.consume(stack)
        : net.minecraft.world.InteractionResultHolder.fail(stack);
  }

  public static boolean introduceAnywhere(
      ServerLevel level, net.minecraft.world.phys.Vec3 point, CnidarianMorph morph) {
    if (morph == CnidarianMorph.JELLYFISH) return spawnJelly(level, point);
    var a = BiologySpawnItem.anchor(level, BlockPos.containing(point));
    var entity = ShoreContent.CNIDARIAN.get().create(level);
    if (entity == null) return false;
    entity.setPos(point);
    entity.initialize(a, morph, true);
    entity.attachment().detach();
    entity.refreshVisualState();
    if (!ManualSpawnPlacement.clear(level, entity)
        || !CnidarianSpace.freeEntity(level, entity)
        || !level.addFreshEntity(entity)) {
      if (a != null) a.participants.remove(entity.getUUID());
      return false;
    }
    EcosystemData.get(level).setDirty();
    return true;
  }

  public boolean attachToShell(ServerLevel l, com.taremon.shores.entity.ShellEntity shell) {
    if (shell.isRemoved() || shell.mineralFragments() <= 0) return false;
    var a = BiologySpawnItem.anchor(l, shell.blockPosition());
    if (a == null) return false;
    var e = ShoreContent.CNIDARIAN.get().create(l);
    if (e == null) return false;
    e.setPos(shell.position());
    e.setMorph(morph);
    var socket = CnidarianShellGrowth.introduction(l, shell, e);
    if (socket == null) return false;
    e.initialize(a, morph, false);
    if (!CnidarianShellGrowth.attach(e, l, shell, socket)) {
      if (a != null) a.participants.remove(e.getUUID());
      return false;
    }
    boolean ok = l.addFreshEntity(e);
    if (!ok) if (a != null) a.participants.remove(e.getUUID());
    return ok;
  }

  public boolean attachToHost(ServerLevel l, net.minecraft.world.entity.Entity host) {
    if (!(host instanceof ColonialHost skin) || !SkinColonies.valid(host)) return false;
    var a = BiologySpawnItem.anchor(l, host.blockPosition());
    if (a == null) return false;
    for (var socket : skin.colonySockets()) {
      if (!skin.colonyExposed(socket)) continue;
      var at = ColonialHost.toWorld(skin.colonyLocalPoint(socket), host.position(), host.getYRot());
      if (!l.hasChunkAt(BlockPos.containing(at))
          || !l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER))
        continue;
      var e = ShoreContent.CNIDARIAN.get().create(l);
      if (e == null) return false;
      e.setPos(at);
      e.initialize(a, morph, false);
      e.born(.08, morph);
      var settle = SettlementFilterFeeding.settlement(e, l, a);
      if (settle == null) {
        if (a != null) a.participants.remove(e.getUUID());
        continue;
      }
      settle.run();
      if (!host.getUUID().equals(e.cycle.skinHost)) {
        if (a != null) a.participants.remove(e.getUUID());
        continue;
      }
      if (l.addFreshEntity(e)) {
        EcosystemData.get(l).setDirty();
        return true;
      }
      if (a != null) a.participants.remove(e.getUUID());
    }
    return false;
  }

  public InteractionResult useOn(UseOnContext c) {
    if (c.getPlayer() == null || !c.getPlayer().isCreative()) return InteractionResult.PASS;
    if (c.getLevel().isClientSide) return InteractionResult.SUCCESS;
    return (spawn((ServerLevel) c.getLevel(), c.getClickedPos(), c.getClickedFace(), morph)
            || introduceAnywhere(
                (ServerLevel) c.getLevel(),
                net.minecraft.world.phys.Vec3.atCenterOf(
                    c.getClickedPos().relative(c.getClickedFace())),
                morph))
        ? InteractionResult.SUCCESS
        : InteractionResult.FAIL;
  }
}

