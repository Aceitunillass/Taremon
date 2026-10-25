package com.taremon.anchorlib;

import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;

/** Library lifecycle; calculations remain in consuming mods. */
@Mod("anchorlib")
public final class AnchorLib {
  public AnchorLib(IEventBus bus) {
    com.taremon.anchorlib.environment.GridWorkConfig.load(
        net.neoforged.fml.loading.FMLPaths.CONFIGDIR
            .get()
            .resolve("anchorlib-grid-work.properties"));
    bus.addListener(com.taremon.anchorlib.overlay.OverlayNetwork::register);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
            com.taremon.anchorlib.overlay.OverlayNetwork.logout(event.getEntity().getUUID()));
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
            com.taremon.anchorlib.overlay.OverlayNetwork.clearServerTransfers());
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
        com.taremon.anchorlib.overlay.OverlayNetwork::tick);
  }
}
