package com.taremon.anchorlib.environmentmodule.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import com.taremon.anchorlib.environmentmodule.EnvironmentContent;
import com.taremon.anchorlib.environmentmodule.sky.LocalSunNetwork;

@EventBusSubscriber(modid = "anchorlib_environment", value = Dist.CLIENT)
public final class EnvironmentClient {
  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
    e.registerBlockEntityRenderer(EnvironmentContent.LOCAL_SUN_ENTITY.get(), LocalSunRenderer::new);
  }

  @SubscribeEvent
  public static void menus(RegisterMenuScreensEvent e) {
    e.register(EnvironmentContent.ORBITAL_MENU.get(), OrbitalScreen::new);
  }

  @SubscribeEvent
  public static void reload(RegisterClientReloadListenersEvent e) {
    e.registerReloadListener(
        (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager ->
            RenderResources.reset(() -> {
              WaveRenderer.clear();
              LocalWeatherRenderer.clear();
              OceanClient.resourcesReloaded();
            }));
  }

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent e) {
    e.enqueueWork(DepthOptics::warmup);
    com.taremon.anchorlib.environmentmodule.structure.StructureNetwork.progressClient =
        SimulationVisuals::receive;
    com.taremon.anchorlib.environmentmodule.structure.StructureNetwork.opticsClient =
        SimulationVisuals::receive;
    NeoForge.EVENT_BUS.addListener(SimulationVisuals::tick);
    NeoForge.EVENT_BUS.addListener(SimulationVisuals::fog);
    NeoForge.EVENT_BUS.addListener(SimulationVisuals::color);
    NeoForge.EVENT_BUS.addListener(SimulationVisuals::hud);
    LocalSunNetwork.client = LocalSkyController::receive;
    com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork.client = OceanClient::receive;
    com.taremon.anchorlib.environmentmodule.structure.StructureNetwork.client =
        p -> {
          var l = net.minecraft.client.Minecraft.getInstance().level;
          if (l != null && l.dimension().location().toString().equals(p.dimension()))
            WaveRenderer.terrainRebuilt(l, p.anchor());
        };
    com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.clientChanged =
        WaveRenderer::terrainChanged;
    com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.clientChunk =
        WaveRenderer::terrainChunk;
    com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.clientReset =
        l -> RenderResources.reset(() -> {
          var current = net.minecraft.client.Minecraft.getInstance().level;
          if (current == null || current == l) WaveRenderer.clear();
        });
    NeoForge.EVENT_BUS.addListener(EnvironmentClient::frame);
    NeoForge.EVENT_BUS.addListener(EnvironmentClient::render);
    NeoForge.EVENT_BUS.addListener(EnvironmentClient::tick);
  }

  private static final com.taremon.anchorlib.client.ClientWorldScope WORLD =
      new com.taremon.anchorlib.client.ClientWorldScope();

  static void prepareWorld() {
    var level = net.minecraft.client.Minecraft.getInstance().level;
    if (WORLD.changed(level)) {
      LocalSkyController.clear();
      WaveRenderer.clear();
      LocalWeatherRenderer.clear();
      ClimateParticles.clear();
      OceanClient.clear();
    }
  }

  private static void frame(RenderFrameEvent.Pre e) { RenderResources.drain(); }

  private static void tick(ClientTickEvent.Post e) {
    prepareWorld();
    var level = net.minecraft.client.Minecraft.getInstance().level;
    if (level == null) {
      LocalSkyController.clear();
      WaveRenderer.clear();
      LocalWeatherRenderer.clear();
      ClimateParticles.clear();
      OceanClient.clear();
    } else {
      WaveRenderer.tick();
      LocalWeatherRenderer.tick();
      ClimateParticles.tick();
      OceanClient.tick();
    }
  }

  private static void render(RenderLevelStageEvent e) {
    if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
      WaveRenderer.render(e);
      OceanClient.render(e);
    } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
      LocalWeatherRenderer.render(e);
    }
  }
}
