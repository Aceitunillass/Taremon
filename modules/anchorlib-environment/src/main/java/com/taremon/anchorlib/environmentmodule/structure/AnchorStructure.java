package com.taremon.anchorlib.environmentmodule.structure;

import com.taremon.anchorlib.environmentmodule.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Transient per-existing-Anchor service. Owns no clock, organism or cell resource. */
public final class AnchorStructure {
  private final EnvironmentAnchor anchor;
  private final StructureSnapshot snapshot;
  private boolean editing;
  private boolean opticsStarted, opticsReady;
  private long visualEpoch = System.nanoTime();
  private long lastVisualTick = Long.MIN_VALUE;
  private int lastVisualState = -1;
  private final java.util.Map<java.util.UUID, Long> sentOptics = new java.util.HashMap<>();
  private int requestedRate = -1;
  private long budgetWorld = Long.MIN_VALUE;
  private int usedVisits;
  public static final int BUILD_BUDGET = 8192;

  public AnchorStructure(EnvironmentAnchor anchor) {
    this.anchor = anchor;
    snapshot =
        new StructureSnapshot(
            anchor.geometry(), anchor.pos().getX(), anchor.pos().getY(), anchor.pos().getZ());
  }

  public StructureSnapshot snapshot() {
    return snapshot;
  }

  public boolean editsAllowed() {
    return anchor.clock().paused() && requestedRate < 0;
  }

  public boolean canScan() {
    return !snapshot.building();
  }

  public int savedRate() {
    return requestedRate < 0 ? anchor.clock().rate() : requestedRate;
  }

  public void rate(int rate) {
    visualEpoch++;
    rate = com.taremon.anchorlib.time.SimulationClock.validRate(rate);
    if (rate == 0) {
      snapshot.cancelBuild();
      requestedRate = -1;
      editing = true;
      anchor.clock().rate(0);
    } else if (snapshot.dirty() || !opticsReady) {
      requestedRate = rate;
      editing = false;
      anchor.clock().rate(0);
      snapshot.begin();
      opticsStarted = false;
      opticsReady = false;
      visualEpoch++;
    } else {
      editing = false;
      requestedRate = -1;
      anchor.clock().rate(rate);
    }
  }

  public void prepare(ServerLevel level) {
    if (budgetWorld != level.getGameTime()) {
      budgetWorld = level.getGameTime();
      usedVisits = 0;
    }
    if (!editing && snapshot.dirty() && !snapshot.building()) {
      if (requestedRate < 0) requestedRate = anchor.clock().rate();
      anchor.clock().rate(0);
      snapshot.begin();
      opticsStarted = false;
      opticsReady = false;
      visualEpoch++;
    }
    if (snapshot.building() && usedVisits < BUILD_BUDGET) {
      snapshot.step(
          new StructureSnapshot.Access() {
            public boolean loaded(int x, int z) {
              return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
            }

            public int state(int x, int y, int z) {
              if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight())
                return Block.getId(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
              return Block.getId(
                  level
                      .getChunkSource()
                      .getChunkNow(x >> 4, z >> 4)
                      .getBlockState(new BlockPos(x, y, z)));
            }
          },
          BUILD_BUDGET - usedVisits);
      usedVisits += snapshot.lastStepVisits;
    }
    if (!editing && !snapshot.dirty() && requestedRate >= 0) {
      var environment = anchor.environment(level);
      if (!opticsStarted) {
        environment.beginVisualOptics();
        opticsStarted = true;
      }
      if ((opticsReady = environment.prepareVisualOptics())
          && anchor.prepareStructuralConsumers(level)) {
        int rate = requestedRate;
        requestedRate = -1;
        anchor.clock().rate(rate);
        StructureNetwork.rebuilt(level, anchor.pos());
        anchor.synchronizeVisuals();
      }
    }
    syncVisuals(level);
  }

  public boolean preparing() {
    return !editing && (requestedRate >= 0 || snapshot.building() || !snapshot.initialized());
  }

  public float preparationProgress() {
    if (lastLevel == null) return 0;
    if (snapshot.dirty()) return (float) (snapshot.progress() * .65);
    var envOptics = anchor.environment(lastLevel).visualOptics();
    return envOptics == null
        ? .65f
        : !envOptics.ready() ? (float) (.65 + .3 * envOptics.progress()) : preparing() ? .99f : 1f;
  }

  private ServerLevel lastLevel;

  private void syncVisuals(ServerLevel level) {
    lastLevel = level;
    boolean waiting = preparing();
    int state = waiting ? 1 : 0;
    boolean immediate = state != lastVisualState;
    if (!immediate && lastVisualTick == level.getGameTime()
        || !immediate && level.getGameTime() % 10 != 0) return;
    lastVisualTick = level.getGameTime();
    lastVisualState = state;
    String stage =
        !waiting && anchor.clock().paused()
            ? "Simulation paused"
            : snapshot.dirty()
                ? "Preparing terrain"
                : anchor.environment(level).visualOptics() == null
                        || !anchor.environment(level).visualOptics().ready()
                    ? "Preparing underwater light"
                    : "Preparing simulation";
    var online = new java.util.HashSet<java.util.UUID>();
    for (var player : level.players())
      if (player.distanceToSqr(
              anchor.pos().getX() + .5, anchor.pos().getY() + .5, anchor.pos().getZ() + .5)
          < Math.pow(anchor.geometry().sideBlocks() + 96, 2)) {
        online.add(player.getUUID());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
            player,
            new StructureNetwork.Progress(
                level.dimension().location().toString(),
                anchor.pos(),
                visualEpoch,
                waiting ? preparationProgress() : 1,
                waiting,
                stage));
        var optics = anchor.environment(level).visualOptics();
        if (optics != null
            && optics.ready()
            && !java.util.Objects.equals(sentOptics.get(player.getUUID()), visualEpoch)) {
          net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
              player,
              new StructureNetwork.Optics(
                  level.dimension().location().toString(),
                  anchor.pos(),
                  visualEpoch,
                  anchor.geometry(),
                  optics.values()));
          sentOptics.put(player.getUUID(), visualEpoch);
        }
      }
    sentOptics.keySet().retainAll(online);
  }

  public BlockState state(ServerLevel level, BlockPos pos) {
    if (editing) return level.getBlockState(pos);
    int id = snapshot.state(pos.getX(), pos.getY(), pos.getZ());
    return id < 0 ? level.getBlockState(pos) : Block.stateById(id);
  }

  public void changed(BlockPos p, BlockState state) {
    if (editsAllowed()) {
      if (anchor.contains(p.getX() + .5, p.getY() + .5, p.getZ() + .5)) editing = true;
      snapshot.changed(p.getX(), p.getY(), p.getZ());
    } else if (snapshot.building()) snapshot.changed(p.getX(), p.getY(), p.getZ());
    else snapshot.patch(p.getX(), p.getY(), p.getZ(), Block.getId(state));
  }

  public void chunk(int x, int z) {
    snapshot.chunk(x, z);
  }

  public String status() {
    return snapshot.building()
        ? "Preparing terrain (" + snapshot.lastReads + " blocks read)"
        : editing && snapshot.dirty()
            ? "Terrain edits pending Resume"
            : snapshot.initialized() ? "Static terrain ready" : "Preparing terrain";
  }

  public void clear() {
    snapshot.clear();
    requestedRate = -1;
    editing = false;
    opticsStarted = opticsReady = false;
    sentOptics.clear();
    lastLevel = null;
  }
}
