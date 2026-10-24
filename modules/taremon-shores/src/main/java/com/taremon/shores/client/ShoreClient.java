package com.taremon.shores.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class ShoreClient {
  @SubscribeEvent
  public static void keys(RegisterKeyMappingsEvent e) {
    e.register(AnimalDialogueClient.TOGGLE);
  }

  @SubscribeEvent
  public static void particles(RegisterParticleProvidersEvent e) {
    e.registerSpriteSet(ShoreContent.WHALE_SPOUT.get(), WhaleSpoutParticle.Provider::new);
  }

  @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
  public static void eggColors(RegisterColorHandlersEvent.Item e) {
    for (var item : ShoreContent.ITEMS.getEntries())
      if (item.getId().getPath().endsWith("_spawn_egg"))
        e.register((stack, index) -> 0xFFFFFFFF, item.get());
  }

  private static final com.taremon.anchorlib.client.ClientWorldScope WORLD =
      new com.taremon.anchorlib.client.ClientWorldScope();
  private static JsonArray markers = new JsonArray();

  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
    e.registerEntityRenderer(ShoreContent.CNIDARIAN.get(), CnidarianRenderer::new);
    ShoreContent.CREATURES
        .values()
        .forEach(t -> e.registerEntityRenderer(t.get(), CreatureRenderer::new));
    ShoreContent.FAUNA.forEach(
        (m, t) -> {
          if (m == com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM)
            e.registerEntityRenderer(
                (net.minecraft.world.entity.EntityType<
                        com.taremon.shores.reef.ReefEchinodermEntity>)
                    (net.minecraft.world.entity.EntityType<?>) t.get(),
                ReefRenderer::new);
          else e.registerEntityRenderer(t.get(), FaunaRenderer::new);
        });
    e.registerEntityRenderer(ShoreContent.REEF_SYMBIONT.get(), ReefSymbiontRenderer::new);
    e.registerEntityRenderer(ShoreContent.FAUNA_LARVA.get(), EggClutchRenderer::new);
    e.registerEntityRenderer(ShoreContent.SHELL.get(), ShellRenderer::new);
    e.registerEntityRenderer(ShoreContent.CARCASS.get(), CarcassRenderer::new);
    e.registerEntityRenderer(ShoreContent.GULL.get(), GullRenderer::new);
    e.registerEntityRenderer(ShoreContent.GULL_NEST.get(), GullNestRenderer::new);
    e.registerEntityRenderer(ShoreContent.BORING_SPONGE.get(), PorousBodyRenderer::new);
    e.registerEntityRenderer(ShoreContent.GASTROPOD_EGG_MASS.get(), EggClutchRenderer::new);
    e.registerEntityRenderer(ShoreContent.HERMIT_EGG_CLUTCH.get(), EggClutchRenderer::new);
    e.registerEntityRenderer(ShoreContent.CHONKY_EGG_CLUTCH.get(), EggClutchRenderer::new);
  }

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent e) {
    com.taremon.shores.audio.AnimalSpeechNetwork.client = AnimalDialogueClient::receive;
    com.taremon.shores.audio.whale.WhaleNetwork.client = WhaleAudioClient::receive;
    InspectorNetwork.clientDocument = InspectorClientData::receive;
    InspectorNetwork.clientSnapshot =
        v -> {
          var o = JsonParser.parseString(v).getAsJsonObject();
          if (o.has("biomassInspector")) BiomassInspectorScreen.receive(o);
          else if (o.has("individualInspector")) CreatureInspectorScreen.receive(v);
          else InspectorScreen.receive(v);
        };
    ShoreOverlayClient.install();
    GuideClient.install();
    e.enqueueWork(FieldClockClient::properties);
    NeoForge.EVENT_BUS.addListener(FieldClockClient::input);
    InspectorNetwork.clientAmbient = n -> {};
    com.taremon.shores.biology.BiologyNetwork.client = BiologyClient::receive;
    InspectorNetwork.clientMarkers = s -> markers = JsonParser.parseString(s).getAsJsonArray();
    NeoForge.EVENT_BUS.addListener(ShoreClient::tick);
    NeoForge.EVENT_BUS.addListener(GuideClient::hud);
    NeoForge.EVENT_BUS.addListener(ShoreClient::overlay);
    NeoForge.EVENT_BUS.addListener(ShoreClient::biology);
    NeoForge.EVENT_BUS.addListener(TranslucentCreaturePass::stage);
    NeoForge.EVENT_BUS.addListener(AttachedColonyRenderIndex::entityJoined);
    NeoForge.EVENT_BUS.addListener(AttachedColonyRenderIndex::entityLeft);
  }

  @SubscribeEvent
  public static void reload(RegisterClientReloadListenersEvent e) {
    e.registerReloadListener(
        (net.minecraft.server.packs.resources.ResourceManagerReloadListener)
            manager -> {
              ShellRenderer.clearCache();
              CarcassRenderer.reload(manager);
              CreatureTranslucency.clearCache();
              TranslucentCreaturePass.clear();
              BivalveAssemblyMotion.reload(manager);
              AttachedColonyRenderIndex.clear();
              for (var view : BiologyClient.VIEWS.values()) view.renderer.resourcesReloaded();
            });
  }

  static void prepareWorld() {
    var mc = Minecraft.getInstance();
    if (WORLD.changed(mc.level)) {
      TranslucentCreaturePass.clear();
      InspectorClientData.clear();
      GuideClient.clear();
      InspectorScreen.snapshot = new JsonObject();
      markers = new JsonArray();
      AttachedColonyRenderIndex.clear();
      InspectorLocate.clear();
    }
  }

  private static void tick(ClientTickEvent.Post e) {
    Minecraft mc = Minecraft.getInstance();
    prepareWorld();
    BiologyClient.tick();
    GuideClient.tick();
    InspectorClientData.warmTick();
    if (mc.level == null || mc.player == null) {
      AttachedColonyRenderIndex.clear();
      markers = new JsonArray();
      InspectorScreen.overlay = false;
      ShoreOverlayClient.binding().clear();
    }
  }

  @SubscribeEvent
  public static void shaders(RegisterShadersEvent event) throws java.io.IOException {
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "taremon_shores", "biology"),
            DefaultVertexFormat.NEW_ENTITY),
        shader -> BiologyRenderer.shader = shader);
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "taremon_shores", "abyssal_glow"),
            DefaultVertexFormat.NEW_ENTITY),
        shader -> AbyssalGlowRenderType.shader = shader);
  }

  private static void biology(RenderLevelStageEvent event) {
    if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES
        || event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
      for (var view : BiologyClient.VIEWS.values()) view.renderer.render(view, event);
    }
  }

  private static double[] vec(JsonArray a) {
    return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
  }

  private static void line(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      float r,
      float g,
      float b) {
    double dx = X - x, dy = Y - y, dz = Z - z;
    float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    if (len < 1e-5) return;
    v.addVertex(p.last(), (float) x, (float) y, (float) z)
        .setColor(r, g, b, .8f)
        .setNormal(p.last(), (float) dx / len, (float) dy / len, (float) dz / len);
    v.addVertex(p.last(), (float) X, (float) Y, (float) Z)
        .setColor(r, g, b, .8f)
        .setNormal(p.last(), (float) dx / len, (float) dy / len, (float) dz / len);
  }

  private static void ring(
      PoseStack p,
      VertexConsumer v,
      double[] c,
      double radius,
      double y,
      float r,
      float g,
      float b) {
    for (int i = 0; i < 64; i++) {
      double a = i * Math.PI / 32, aa = (i + 1) * Math.PI / 32;
      line(
          p,
          v,
          c[0] + Math.cos(a) * radius,
          y,
          c[2] + Math.sin(a) * radius,
          c[0] + Math.cos(aa) * radius,
          y,
          c[2] + Math.sin(aa) * radius,
          r,
          g,
          b);
    }
  }

  private static void overlay(RenderLevelStageEvent e) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) return;
    if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
    InspectorLocate.render(e);
    boolean held =
        mc.player.getMainHandItem().is(ShoreContent.ANCHOR_ITEM.get())
            || mc.player.getOffhandItem().is(ShoreContent.ANCHOR_ITEM.get());
    if (!held && !InspectorScreen.overlay) return;
    PoseStack p = e.getPoseStack();
    p.pushPose();
    Vec3 camera = e.getCamera().getPosition();
    p.translate(-camera.x, -camera.y, -camera.z);
    var buffers = mc.renderBuffers().bufferSource();
    VertexConsumer v = buffers.getBuffer(RenderType.lines());
    if (held)
      for (JsonElement m : markers) {
        double[] c = vec(m.getAsJsonArray());
        LevelRenderer.renderLineBox(
            p,
            v,
            new AABB(c[0] - .25, c[1] - .25, c[2] - .25, c[0] + .25, c[1] + .25, c[2] + .25),
            .8f,
            .85f,
            .3f,
            1);
      }
    if (InspectorScreen.overlay)
      for (JsonElement m : markers) {
        double[] c = vec(m.getAsJsonArray());
        var row = m.getAsJsonArray();
        var geometry =
            row.size() > 4
                ? new com.taremon.anchorlib.environment.AnchorGeometry(
                    com.taremon.anchorlib.environment.AnchorShape.values()[row.get(3).getAsInt()],
                    3,
                    row.get(4).getAsInt())
                : com.taremon.anchorlib.environment.AnchorGeometry.LEGACY;
        for (int i = 0; i < geometry.horizontalCount(); i++) {
          long k = geometry.keyAtIndex(i);
          double x = c[0] + 3 * CellKey3D.x(k) - 1.5, z = c[2] + 3 * CellKey3D.z(k) - 1.5;
          for (int axis : new int[] {0, 2})
            for (int sign : new int[] {-1, 1})
              if (!geometry.horizontal(
                  CellKey3D.x(k) + (axis == 0 ? sign : 0),
                  CellKey3D.z(k) + (axis == 2 ? sign : 0))) {
                double a = axis == 0 ? x + (sign > 0 ? 3 : 0) : x,
                    b = axis == 2 ? z + (sign > 0 ? 3 : 0) : z,
                    A = axis == 0 ? a : a + 3,
                    B = axis == 2 ? b : b + 3;
                line(
                    p,
                    v,
                    a,
                    c[1] - geometry.sideBlocks() / 2.,
                    b,
                    A,
                    c[1] - geometry.sideBlocks() / 2.,
                    B,
                    .3f,
                    .85f,
                    .8f);
                line(
                    p,
                    v,
                    a,
                    c[1] + geometry.sideBlocks() / 2.,
                    b,
                    A,
                    c[1] + geometry.sideBlocks() / 2.,
                    B,
                    .3f,
                    .85f,
                    .8f);
                line(
                    p,
                    v,
                    a,
                    c[1] - geometry.sideBlocks() / 2.,
                    b,
                    a,
                    c[1] + geometry.sideBlocks() / 2.,
                    b,
                    .3f,
                    .85f,
                    .8f);
              }
        }
      }
    JsonObject s = InspectorScreen.snapshot;
    if (InspectorScreen.overlay && s.has("selected")) {
      JsonObject d = s.getAsJsonObject("selected");
      if (d.has("position")) {
        double[] at = vec(d.getAsJsonArray("position"));
        if (d.has("id")
            && mc.level.getEntity(d.get("id").getAsInt())
                instanceof com.taremon.shores.entity.ArticulatedBody creature)
          at = new double[] {creature.getX(), creature.getY(), creature.getZ()};
        if (d.has("targetPosition")) {
          double[] t = vec(d.getAsJsonArray("targetPosition"));
          line(p, v, at[0], at[1] + .3, at[2], t[0], t[1] + .3, t[2], 1, .35f, .3f);
        }
        if (d.has("home")) {
          double[] h = vec(d.getAsJsonArray("home"));
          line(p, v, at[0], at[1] + .2, at[2], h[0], h[1] + .2, h[2], .5f, .65f, 1);
          ring(
              p,
              v,
              h,
              d.has("morph") && d.get("morph").getAsString().equals("CHONKY_SHRIMP") ? 8 : 1,
              h[1] + .1,
              .5f,
              .65f,
              1);
        }
      }
    }
    buffers.endBatch(RenderType.lines());
    p.popPose();
  }
}
