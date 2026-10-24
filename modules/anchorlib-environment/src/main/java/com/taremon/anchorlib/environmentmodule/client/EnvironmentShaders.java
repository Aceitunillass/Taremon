package com.taremon.anchorlib.environmentmodule.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

@EventBusSubscriber(
    modid = "anchorlib_environment",
    value = Dist.CLIENT,
    bus = EventBusSubscriber.Bus.MOD)
public final class EnvironmentShaders {
  public static ShaderInstance waves, clouds;

  @SubscribeEvent
  public static void register(RegisterShadersEvent event) throws java.io.IOException {
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "local_waves"),
            DefaultVertexFormat.PARTICLE),
        shader -> waves = shader);
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "local_clouds"),
            DefaultVertexFormat.POSITION_COLOR),
        shader -> clouds = shader);
  }

  private EnvironmentShaders() {}
}
