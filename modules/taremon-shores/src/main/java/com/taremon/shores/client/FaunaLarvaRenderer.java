package com.taremon.shores.client;

import com.taremon.shores.entity.EggClutchEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.model.GeoModel;

public final class FaunaLarvaRenderer extends GeoEntityRenderer<EggClutchEntity> {
  @Override
  public net.minecraft.client.renderer.RenderType getRenderType(
      EggClutchEntity e,
      ResourceLocation t,
      net.minecraft.client.renderer.MultiBufferSource b,
      float p) {
    return net.minecraft.client.renderer.RenderType.entityCutoutNoCull(t);
  }

  public FaunaLarvaRenderer(EntityRendererProvider.Context c) {
    super(
        c,
        new GeoModel<>() {
          private ResourceLocation loc(String p) {
            return ResourceLocation.fromNamespaceAndPath("taremon_shores", p);
          }

          public ResourceLocation getModelResource(EggClutchEntity e) {
            return loc("geo/fauna_larva.geo.json");
          }

          public ResourceLocation getTextureResource(EggClutchEntity e) {
            return loc("textures/entity/fauna_larva.png");
          }

          public ResourceLocation getAnimationResource(EggClutchEntity e) {
            return loc("animations/fauna_larva.animation.json");
          }
        });
    shadowRadius = 0;
  }
}
