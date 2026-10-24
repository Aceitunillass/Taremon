package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.OverlayNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import java.util.*;

@EventBusSubscriber(modid = "anchorlib", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class SpatialOverlayClient {
  private static final Map<String, OverlayClientBinding> BINDINGS = new LinkedHashMap<>();

  private SpatialOverlayClient() {}

  public static void install(OverlayClientBinding binding) {
    BINDINGS.put(binding.cache().registry().id(), binding);
    OverlayNetwork.clientSnapshot =
        packet -> {
          var b = BINDINGS.get(packet.registry());
          if (b != null) {
            b.syncContext(Minecraft.getInstance());
            b.cache().receive(packet);
          }
        };
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    BINDINGS.values().forEach(b -> b.tick(mc));
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) return;
    for (var b : BINDINGS.values())
      if (b.cache().selection().active() && b.visible(mc)) b.renderer().render(event);
  }

  @SubscribeEvent
  public static void hud(RenderGuiEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (mc.player == null) return;
    BINDINGS.values().forEach(b -> OverlayUi.hud(b, event.getGuiGraphics(), mc));
  }
}
