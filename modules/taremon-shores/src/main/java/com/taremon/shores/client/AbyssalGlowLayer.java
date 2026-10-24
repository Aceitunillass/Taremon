package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.shores.fauna.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public final class AbyssalGlowLayer extends GeoRenderLayer<MetabolicBody> {
  private static final java.util.Map<String, ResourceLocation> TEXTURES = new java.util.HashMap<>();

  public AbyssalGlowLayer(GeoRenderer<MetabolicBody> renderer) {
    super(renderer);
  }

  public static int frame(double time, int seed) {
    return Math.floorMod((int) Math.floor(time / 5) + seed, 6);
  }

  public static String key(MetabolicBody e, float partial) {
    return e.morph().key()
        + (e.baby() ? "_baby" : "")
        + (e.morph() == FaunaMorph.DEEP_HAGFISH
            ? "_p" + Math.floorMod(e.visualPhenotype(), 26)
            : "")
        + "_glow_"
        + frame(e.presentationTime(partial), e.getUUID().hashCode());
  }

  @Override
  public void render(
      PoseStack pose,
      MetabolicBody e,
      BakedGeoModel model,
      RenderType original,
      MultiBufferSource buffers,
      VertexConsumer ignored,
      float partial,
      int light,
      int overlay) {
    if (!e.morph().deep()
        || !e.isAlive()
        || e.clip().equals("death")
        || e.morph() == FaunaMorph.DEEP_SEA_CUCUMBER && !e.defensiveGlow()) return;
    var texture =
        TEXTURES.computeIfAbsent(
            key(e, partial),
            k ->
                ResourceLocation.fromNamespaceAndPath(
                    "taremon_shores", "textures/entity/" + k + ".png"));
    var type = AbyssalGlowRenderType.of(texture);
    getRenderer()
        .reRender(
            model,
            pose,
            buffers,
            e,
            type,
            buffers.getBuffer(type),
            partial,
            LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,
            -1);
  }
}
