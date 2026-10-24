package com.taremon.shores.environment;

import com.taremon.anchorlib.environmentmodule.*;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.overlay.ShoreOverlays;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import java.util.*;

public final class ShoreEnvironmentIntegration {
  public static void install() {
    EnvironmentHosts.install(
        new EnvironmentHosts.Provider() {
          public Collection<? extends EnvironmentAnchor> anchors(ServerLevel l) {
            return EcosystemData.get(l).anchors.values();
          }

          public void rebuild(ServerLevel l, EnvironmentAnchor a) {
            if (a instanceof EcosystemData.Anchor shore && shore.cachedSpatial() != null)
              shore.cachedSpatial().invalidateAll();
          }

          public void changed(ServerLevel l, BlockPos p) {
            ShoreOverlays.changed(l, p);
            for (var a : EcosystemData.get(l).anchors.values())
              if (a.cachedSpatial() != null) a.cachedSpatial().invalidate(p);
          }

          public void chunk(ServerLevel l, int x, int z) {
            ShoreOverlays.chunk(l, x, z);
            for (var a : EcosystemData.get(l).anchors.values())
              if (a.cachedSpatial() != null) a.cachedSpatial().invalidateChunk(x, z);
          }

          public void removed(ServerLevel l, UUID id) {
            ShoreOverlays.removed(l, id);
          }

          public void unloaded(ServerLevel l) {
            ShoreOverlays.unloaded(l);
          }

          public void invalidate() {
            ShoreOverlays.REGISTRY.invalidateAll();
          }

          public void clear() {
            ShoreOverlays.REGISTRY.clearCaches();
          }
        });
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
        ShoreEnvironmentIntegration::reload);
  }

  private static void reload(net.neoforged.neoforge.event.AddReloadListenerEvent e) {
    e.addListener(
        (net.minecraft.server.packs.resources.ResourceManagerReloadListener)
            com.taremon.shores.biology.BiologyRates::reload);
  }
}
