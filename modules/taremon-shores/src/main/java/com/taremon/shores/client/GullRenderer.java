package com.taremon.shores.client;

import com.taremon.shores.entity.FlightBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.animation.AnimationState;

/** Native textured cuboids and zero-thickness planes; no scaled pixel sculptures. */
public final class GullRenderer extends GeoEntityRenderer<FlightBody> {
  public GullRenderer(EntityRendererProvider.Context c) {
    super(c, new Model());
    shadowRadius = 0;
  }

  @Override
  public RenderType getRenderType(
      FlightBody e, ResourceLocation t, MultiBufferSource buffers, float partial) {
    return RenderType.entityCutoutNoCull(t);
  }

  @Override
  public void render(
      FlightBody e, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    if (e.isAlive()) super.render(e, yaw, partial, p, b, light);
  }

  private static class Model extends GeoModel<FlightBody> {
    private final java.util.Map<FlightBody, GullPose.Buffer> poses = new java.util.WeakHashMap<>();

    private ResourceLocation loc(String p) {
      return ResourceLocation.fromNamespaceAndPath("taremon_shores", p);
    }

    public ResourceLocation getModelResource(FlightBody e) {
      return loc("geo/" + (e.baby() ? "gull_baby" : "gull") + ".geo.json");
    }

    private ResourceLocation openTextureResource(FlightBody e) {
      return loc("textures/entity/" + (e.baby() ? "gull_baby" : "gull") + ".png");
    }

    public ResourceLocation getAnimationResource(FlightBody e) {
      return loc("animations/gull.animation.json");
    }

    public ResourceLocation getTextureResource(FlightBody e) {
      return Blink.texture(
          openTextureResource(e), e.visualAction(), e.visualTime(0), e.getUUID().hashCode());
    }

    @Override
    public void setCustomAnimations(FlightBody e, long id, AnimationState<FlightBody> state) {
      ExpressivePose.apply(
          this,
          "GULL",
          e.flying() ? "FLIGHT" : e.visualAction(),
          e.visualTime(state.getPartialTick()),
          e.getUUID().hashCode());
      for (var entry :
          GullPose.sample(
                  poses.computeIfAbsent(e, v -> new GullPose.Buffer()),
                  e.visualAction(),
                  e.visualAction().equals("STARTLE")
                      ? e.visualCueTime(state.getPartialTick())
                      : e.visualActionTime(state.getPartialTick()),
                  e.visualTime(state.getPartialTick()),
                  !com.taremon.shores.biology.RestingMotion.quiet(e.visualAction())
                      && e.getDeltaMovement().horizontalDistanceSqr() > .0001
                      && !e.flying(),
                  e.baby(),
                  net.minecraft.util.Mth.clamp(
                      net.minecraft.util.Mth.wrapDegrees(e.yHeadRot - e.yBodyRot), -25, 25))
              .entrySet())
        getBone(entry.getKey())
            .ifPresent(
                b -> {
                  var p = entry.getValue();
                  b.setRotX(p.x());
                  b.setRotY(p.y());
                  b.setRotZ(p.z());
                  b.setPosY(p.offsetY());
                  b.setHidden(p.hidden());
                });
      getBone("bill_lower")
          .ifPresent(
              b ->
                  b.setRotX(
                      b.getRotX() - e.vocalBeak(state.getPartialTick()) * (float) (Math.PI / 180)));
      CoordinatedPose.apply(this, e, e, state.getPartialTick(), e.ecologicalRate());
    }
  }
}
