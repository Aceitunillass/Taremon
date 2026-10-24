package com.taremon.anchorlib.overlay.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

@EventBusSubscriber(modid = "anchorlib", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class OverlayShaders {
  public static ShaderInstance arrows;

  @SubscribeEvent
  public static void register(RegisterShadersEvent event) throws java.io.IOException {
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath("anchorlib", "overlay_arrows"),
            DefaultVertexFormat.POSITION_TEX_COLOR),
        shader -> arrows = shader);
  }

  private OverlayShaders() {}
}
