package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environmentmodule.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Events invalidate existing materialized caches; no per-block environmental simulation. */
public final class EnvironmentEvents {
  private record Entry(EnvironmentAnchor anchor, MarineEnvironment environment) {}

  private static final Map<ServerLevel, List<Entry>> ACTIVE = new IdentityHashMap<>();

  public static void register(ServerLevel l, EnvironmentAnchor a, MarineEnvironment e) {
    ACTIVE.computeIfAbsent(l, k -> new ArrayList<>()).add(new Entry(a, e));
  }

  public static void remove(ServerLevel l, EnvironmentAnchor a) {
    com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork.forgetAnchor(
        l.dimension().location().toString(), a.id());
    EnvironmentHosts.provider().removed(l, a.id());
    var v = ACTIVE.get(l);
    if (v != null) v.removeIf(e -> e.anchor == a);
  }

  public static void changed(ServerLevel l, BlockPos p) {
    BarrierLightTrace.changed(l);
    for (var a : EnvironmentHosts.anchors(l))
      if (a.structure() != null) a.structure().changed(p, l.getBlockState(p));
    EnvironmentHosts.provider().changed(l, p);
    var v = ACTIVE.get(l);
    if (v != null) for (var e : v) e.environment.invalidateBlock(p.getX(), p.getY(), p.getZ());
  }

  public static void chunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load e) {
    chunk(e);
  }

  public static void chunkUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload e) {
    chunk(e);
  }

  private static void chunk(net.neoforged.neoforge.event.level.ChunkEvent event) {
    if (event.getLevel() instanceof net.minecraft.world.level.Level l && l.isClientSide) {
      var p = event.getChunk().getPos();
      com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.clientChunk.changed(
          l, p.x, p.z);
    }
    if (event.getLevel() instanceof ServerLevel l) {
      BarrierLightTrace.changed(l);
      var p = event.getChunk().getPos();
      for (var a : EnvironmentHosts.anchors(l))
        if (a.structure() != null) a.structure().chunk(p.x, p.z);
      EnvironmentHosts.provider().chunk(l, p.x, p.z);
      var v = ACTIVE.get(l);
      if (v != null) for (var e : v) e.environment.invalidateChunk(p.x, p.z);
    }
  }

  public static void rebuild(ServerLevel l, EnvironmentAnchor a) {
    EnvironmentHosts.provider().invalidate();
    if (a.structure() != null) a.structure().snapshot().invalidateAll();
    a.environment(l).invalidateAll();
    EnvironmentHosts.provider().rebuild(l, a);
  }

  public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload e) {
    if (e.getLevel() instanceof ServerLevel l) {
      com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork.forgetDimension(
          l.dimension().location().toString());
      ACTIVE.remove(l);
      EnvironmentHosts.provider().unloaded(l);
    }
  }

  public static void tags(net.neoforged.neoforge.event.TagsUpdatedEvent e) {
    if (e.getUpdateCause()
        == net.neoforged.neoforge.event.TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
      invalidate();
      for (var v : ACTIVE.values()) for (var q : v) q.anchor.clearTerrainSurvey();
    }
  }

  private static void invalidate() {
    EnvironmentHosts.provider().invalidate();
    for (var entry : ACTIVE.entrySet())
      for (var q : entry.getValue()) {
        q.environment.invalidateAll();
        if (q.anchor.structure() != null) q.anchor.structure().snapshot().invalidateAll();
        EnvironmentHosts.provider().rebuild(entry.getKey(), q.anchor);
      }
  }

  public static void clear() {
    com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork.clear();
    ACTIVE.clear();
    EnvironmentHosts.provider().clear();
  }

  public static void reload(net.neoforged.neoforge.event.AddReloadListenerEvent e) {
    e.addListener(
        (net.minecraft.server.packs.resources.ResourceManagerReloadListener)
            m -> {
              SourceIntensities.reload(m);
              invalidate();
            });
  }
}
