package com.taremon.anchorlib.environmentmodule.structure;

import com.taremon.anchorlib.environmentmodule.EnvironmentHosts;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;

/** Server authority. Existing Inspector pause is the only edit gate. */
public final class ConstructionPolicy {
  private static final Map<UUID, Long> messages = new HashMap<>();
  private static final ThreadLocal<BlockPos> internal = new ThreadLocal<>();
  public static java.util.function.BiConsumer<Level, BlockPos> clientChanged = (l, p) -> {};

  public interface ChunkNotice {
    void changed(Level l, int x, int z);
  }

  public static ChunkNotice clientChunk = (l, x, z) -> {};
  public static java.util.function.Consumer<Level> clientReset = l -> {};

  public static boolean blocked(Level level, BlockPos p) {
    if (!(level instanceof ServerLevel server) || p.equals(internal.get())) return false;
    for (var a : EnvironmentHosts.anchors(server))
      if (a.contains(p.getX() + .5, p.getY() + .5, p.getZ() + .5)
          && (a.structure() == null ? !a.clock().paused() : !a.structure().editsAllowed()))
        return true;
    return false;
  }

  public static void notify(net.minecraft.world.entity.player.Player player) {
    if (!(player instanceof ServerPlayer p)) return;
    long now = p.serverLevel().getGameTime();
    long last = messages.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2);
    if (now - last >= 20) {
      messages.put(p.getUUID(), now);
      p.displayClientMessage(
          Component.translatable("message.taremon_shores.construction_unavailable"), true);
    }
  }

  public static boolean reject(
      Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
    if (!blocked(level, pos)) return false;
    notify(player);
    if (player instanceof ServerPlayer p) {
      p.connection.send(
          new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level, pos));
      p.containerMenu.broadcastChanges();
    }
    return true;
  }

  /** Only existing climate snow/melt uses this scope. Not exposed as a player bypass. */
  public static boolean climateSet(ServerLevel level, BlockPos pos, BlockState next, int flags) {
    var previous = internal.get();
    internal.set(pos.immutable());
    try {
      return level.setBlock(pos, next, flags);
    } finally {
      if (previous == null) internal.remove();
      else internal.set(previous);
    }
  }

  public static void install() {
    var bus = NeoForge.EVENT_BUS;
    bus.addListener(ConstructionPolicy::breakBlock);
    bus.addListener(ConstructionPolicy::click);
    bus.addListener(ConstructionPolicy::tool);
    bus.addListener(ConstructionPolicy::piston);
    bus.addListener(ConstructionPolicy::explosion);
    bus.addListener(ConstructionPolicy::commands);
    bus.addListener(ConstructionPolicy::unload);
  }

  private static void breakBlock(BlockEvent.BreakEvent e) {
    if (e.getLevel() instanceof Level l && reject(l, e.getPos(), e.getPlayer()))
      e.setCanceled(true);
  }

  private static void click(PlayerInteractEvent.RightClickBlock e) {
    if (!(e.getLevel() instanceof ServerLevel l)) return;
    var p = e.getPos();
    var block = l.getBlockState(p).getBlock();
    var item = e.getItemStack().getItem();
    boolean manual =
        block instanceof DoorBlock
            || block instanceof TrapDoorBlock
            || block instanceof FenceGateBlock
            || block instanceof LeverBlock
            || block instanceof ButtonBlock
            || block instanceof RepeaterBlock
            || block instanceof ComparatorBlock
            || block instanceof NoteBlock
            || block instanceof AbstractCauldronBlock
            || block instanceof FlowerPotBlock
            || block instanceof PumpkinBlock
            || block instanceof CakeBlock
            || block instanceof CandleBlock
            || block instanceof CandleCakeBlock
            || block instanceof CampfireBlock
            || block instanceof BeehiveBlock
            || block instanceof ComposterBlock;
    boolean terrainItem =
        item instanceof BoneMealItem
            || item instanceof FlintAndSteelItem
            || item instanceof FireChargeItem
            || item instanceof HoeItem
            || item instanceof AxeItem
            || item instanceof ShovelItem
            || item instanceof ShearsItem;
    boolean denied = (manual || terrainItem) && reject(l, p, e.getEntity());
    if (!denied && (item instanceof FlintAndSteelItem || item instanceof FireChargeItem))
      denied = reject(l, p.relative(e.getFace()), e.getEntity());
    if (denied) {
      e.setCanceled(true);
      e.setCancellationResult(InteractionResult.FAIL);
    }
  }

  private static void tool(BlockEvent.BlockToolModificationEvent e) {
    if (e.getLevel() instanceof Level l && blocked(l, e.getPos())) {
      notify(e.getPlayer());
      e.setCanceled(true);
    }
  }

  private static void piston(PistonEvent.Pre e) {
    if (!(e.getLevel() instanceof Level l)) return;
    boolean stop = blocked(l, e.getPos()) || blocked(l, e.getFaceOffsetPos());
    var resolver = e.getStructureHelper();
    if (resolver != null && resolver.resolve()) {
      var direction =
          e.getPistonMoveType().isExtend ? e.getDirection() : e.getDirection().getOpposite();
      for (var p : resolver.getToPush()) stop |= blocked(l, p) || blocked(l, p.relative(direction));
      for (var p : resolver.getToDestroy()) stop |= blocked(l, p);
    }
    if (stop) e.setCanceled(true);
  }

  private static void explosion(ExplosionEvent.Detonate e) {
    e.getAffectedBlocks().removeIf(p -> blocked(e.getLevel(), p));
  }

  private static void commands(net.neoforged.neoforge.event.RegisterCommandsEvent e) {
    e.getDispatcher()
        .register(
            net.minecraft.commands.Commands.literal("taremon_geometry")
                .requires(s -> s.hasPermission(2))
                .then(
                    net.minecraft.commands.Commands.literal("rebuild")
                        .executes(
                            c -> {
                              var l = c.getSource().getLevel();
                              var p = c.getSource().getPosition();
                              int n = 0;
                              for (var a : EnvironmentHosts.anchors(l))
                                if (a.contains(p.x, p.y, p.z) && a.structure() != null) {
                                  if (!a.clock().paused() || !a.structure().editsAllowed()) {
                                    c.getSource()
                                        .sendFailure(
                                            Component.literal(
                                                "Pause the ecosystem before rebuilding external terrain edits."));
                                    return 0;
                                  }
                                  a.structure().snapshot().invalidateAll();
                                  com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents
                                      .rebuild(l, a);
                                  n++;
                                }
                              c.getSource()
                                  .sendSuccess(
                                      () ->
                                          Component.literal(
                                              "Terrain invalidated. Finish/flush external edits, then Resume in the Inspector."),
                                      false);
                              return n;
                            }))
                .then(
                    net.minecraft.commands.Commands.literal("status")
                        .executes(
                            c -> {
                              var l = c.getSource().getLevel();
                              var p = c.getSource().getPosition();
                              for (var a : EnvironmentHosts.anchors(l))
                                if (a.contains(p.x, p.y, p.z) && a.structure() != null) {
                                  var s = a.structure().snapshot();
                                  c.getSource()
                                      .sendSuccess(
                                          () ->
                                              Component.literal(
                                                  a.structure().status()
                                                      + "; reads="
                                                      + s.reads
                                                      + " rebuilds="
                                                      + s.rebuilds
                                                      + " bytes="
                                                      + s.bytes()),
                                          false);
                                  return 1;
                                }
                              return 0;
                            })));
  }

  private static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload e) {
    if (e.getLevel() instanceof ServerLevel l)
      for (var a : EnvironmentHosts.anchors(l))
        if (a.structure() != null) a.structure().clear();
        else {
        }
    // Integrated-server unloads must never invoke client render teardown.
    if (e.getLevel() instanceof Level l && l.isClientSide) clientReset.accept(l);
    messages.clear();
  }

  private ConstructionPolicy() {}
}
