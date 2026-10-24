package com.taremon.shores.biology;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Spawn-egg UX without manufacturing Entities for cells or sessile individuals. */
public final class BiologySpawnItem extends Item {
  public final String kind;

  public BiologySpawnItem(String kind) {
    super(new Item.Properties());
    this.kind = kind;
  }

  private static AlgalMorph selectedMorph(String kind) {
    if(!kind.startsWith("algae_"))return null;
    try{return AlgalMorph.valueOf(kind.substring(6).toUpperCase(java.util.Locale.ROOT));}
    catch(IllegalArgumentException e){return null;}
  }
  public static EcosystemData.Anchor anchor(ServerLevel level, BlockPos pos) {
    return EcosystemData.get(level).anchors.values().stream()
        .filter(a -> a.contains(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5))
        .findFirst()
        .orElse(null);
  }

  public static boolean introduce(ServerLevel level, BlockPos pos, String kind) {
    var a = anchor(level, pos);
    if (a == null) return false;
    long key =
        a.grid(level.dimension().location().toString())
            .cellAt(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    var spatial = a.spatial(level);
    boolean ok;
    if (kind.equals("macroalgae") || selectedMorph(kind)!=null || kind.equals("coral"))
      ok =
          spatial.spawn(
                  key,
                  (kind.equals("macroalgae") || selectedMorph(kind)!=null)
                      ? SessileOrganism.Kind.MACROALGAE
                      : SessileOrganism.Kind.CORAL, null, selectedMorph(kind))
              != null;
    else if (kind.equals("boring_sponge")) {
      var in = spatial.request(key);
      if (in == null || in.dirty || !in.loaded || !in.aquatic || in.supports.isEmpty())
        return false;
      var s = in.supports.getFirst();
      var sponge = ShoreContent.BORING_SPONGE.get().create(level);
      if (sponge == null) return false;
      sponge.setPos(a.pos.getX() + s.x(), a.pos.getY() + s.y(), a.pos.getZ() + s.z());
      sponge.initializeManual(a);
      sponge.attachment().substrate(s.block());
      sponge.syncLifeMode();
      if (!level.noCollision(sponge, sponge.getBoundingBox())
          || !SessileClearance.free(level, a, sponge.getBoundingBox(), null)) {
        a.spongeColonies.remove(sponge.getUUID());
        return false;
      }
      ok = level.addFreshEntity(sponge);
    } else {
      CellResources.Resource r =
          switch (kind) {
            case "phytoplankton" -> CellResources.Resource.PHYTOPLANKTON;
            case "zooplankton" -> CellResources.Resource.ZOOPLANKTON;
            case "detritus" -> CellResources.Resource.DETRITUS;
            case "abiotic" -> CellResources.Resource.ABIOTIC;
            default -> null;
          };
      ok = r != null && spatial.add(key, r, BiologyRates.get("spawn_" + kind));
    }
    if (ok) EcosystemData.get(level).setDirty();
    return ok;
  }

  public static boolean introduceOn(
      ServerLevel level, BlockPos block, net.minecraft.core.Direction face, String kind) {
    var pos = block.relative(face);
    var a = anchor(level, pos);
    if (a == null) return false;
    long key =
        a.grid(level.dimension().location().toString())
            .cellAt(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    var spatial = a.spatial(level);
    var support = spatial.clickedSupport(key, block, face);
    if (support == null) return false;
    boolean ok;
    if (kind.equals("macroalgae") || selectedMorph(kind)!=null || kind.equals("coral"))
      ok =
          spatial.spawn(
                  key,
                  (kind.equals("macroalgae") || selectedMorph(kind)!=null)
                      ? SessileOrganism.Kind.MACROALGAE
                      : SessileOrganism.Kind.CORAL,
                  support, selectedMorph(kind))
              != null;
    else if (kind.equals("boring_sponge")) {
      var sponge = ShoreContent.BORING_SPONGE.get().create(level);
      if (sponge == null) return false;
      sponge.setPos(
          a.pos.getX() + support.x(), a.pos.getY() + support.y(), a.pos.getZ() + support.z());
      sponge.initializeManual(a);
      sponge.attachment().substrate(block.asLong());
      sponge.syncLifeMode();
      if (!level.noCollision(sponge, sponge.getBoundingBox())
          || !SessileClearance.free(level, a, sponge.getBoundingBox(), null)) {
        a.spongeColonies.remove(sponge.getUUID());
        return false;
      }
      ok = level.addFreshEntity(sponge);
    } else return introduce(level, pos, kind);
    if (ok) EcosystemData.get(level).setDirty();
    return ok;
  }

  public static boolean manualSponge(ServerLevel l, net.minecraft.world.phys.Vec3 at) {
    var e = ShoreContent.BORING_SPONGE.get().create(l);
    if (e == null) return false;
    e.setPos(at);
    var a = anchor(l, e.blockPosition());
    e.initializeManual(a);
    e.attachment().detach();
    e.syncLifeMode();
    if (!ManualSpawnPlacement.clear(l, e) || !l.addFreshEntity(e)) {
      if (a != null) a.spongeColonies.remove(e.getUUID());
      return false;
    }
    if (a != null) a.participants.register(e);
    return true;
  }

  @Override
  public net.minecraft.world.InteractionResultHolder<ItemStack> use(
      net.minecraft.world.level.Level l,
      net.minecraft.world.entity.player.Player p,
      net.minecraft.world.InteractionHand hand) {
    var stack = p.getItemInHand(hand);
    if (!kind.equals("boring_sponge") || !p.isCreative())
      return net.minecraft.world.InteractionResultHolder.pass(stack);
    if (!(l instanceof ServerLevel server))
      return net.minecraft.world.InteractionResultHolder.success(stack);
    var at = ManualSpawnPlacement.ahead(l, p);
    return at != null && manualSponge(server, at)
        ? net.minecraft.world.InteractionResultHolder.success(stack)
        : net.minecraft.world.InteractionResultHolder.fail(stack);
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    var player = context.getPlayer();
    if (player == null || !player.isCreative()) return InteractionResult.PASS;
    if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
    var level = (ServerLevel) context.getLevel();
    BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
    boolean ok =
        kind.equals("macroalgae") || selectedMorph(kind)!=null || kind.equals("coral") || kind.equals("boring_sponge")
            ? introduceOn(level, context.getClickedPos(), context.getClickedFace(), kind)
            : introduce(level, pos, kind);
    if (!ok && kind.equals("boring_sponge"))
      ok = manualSponge(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
    if (!ok && kind.equals("phytoplankton")
        || !ok && kind.equals("zooplankton")
        || !ok && kind.equals("detritus")
        || !ok && kind.equals("abiotic")) ok = introduce(level, context.getClickedPos(), kind);
    player.displayClientMessage(
        Component.literal(
            ok
                ? "Introduced " + kind + " in local EnvironmentalCell"
                : "Needs a loaded aquatic Anchor cell; sessile life also needs a free substrate support. Retry if survey is pending."),
        true);
    return ok ? InteractionResult.SUCCESS : InteractionResult.FAIL;
  }
}
