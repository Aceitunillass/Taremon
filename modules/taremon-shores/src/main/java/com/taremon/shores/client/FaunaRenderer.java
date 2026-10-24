package com.taremon.shores.client;

import com.taremon.shores.fauna.MetabolicBody;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class FaunaRenderer extends GeoEntityRenderer<MetabolicBody> {
  public FaunaRenderer(EntityRendererProvider.Context c) {
    super(c, new Model());
    shadowRadius = 0;
    addRenderLayer(new AbyssalGlowLayer(this));
  }

  private int materialPass; // 0: ordinary/emission, 1: opaque anatomy, 2: translucent skin

  private static boolean opaqueBone(String name) {
    return name.startsWith("organs_") || name.contains("eye");
  }

  @Override
  public void renderCubesOfBone(
      com.mojang.blaze3d.vertex.PoseStack pose,
      software.bernie.geckolib.cache.object.GeoBone bone,
      com.mojang.blaze3d.vertex.VertexConsumer vertices,
      int light,
      int overlay,
      int color) {
    if (materialPass == 1 && !opaqueBone(bone.getName())
        || materialPass == 2 && opaqueBone(bone.getName())) return;
    super.renderCubesOfBone(pose, bone, vertices, light, overlay, color);
  }

  @Override
  public void renderRecursively(
      com.mojang.blaze3d.vertex.PoseStack pose,
      MetabolicBody e,
      software.bernie.geckolib.cache.object.GeoBone bone,
      RenderType type,
      MultiBufferSource buffers,
      com.mojang.blaze3d.vertex.VertexConsumer vertices,
      boolean reRender,
      float partial,
      int light,
      int overlay,
      int color) {
    boolean split =
        e.morph() == com.taremon.shores.fauna.FaunaMorph.DEEP_SEA_CUCUMBER
            || e.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB
                && ShoreCrabAppearance.translucent(e.visualPhenotype());
    if (!reRender && materialPass == 0 && bone.getParent() == null && split) {
      var opaque = RenderType.entityCutoutNoCull(getTextureLocation(e));
      try {
        materialPass = 1;
        super.renderRecursively(
            pose,
            e,
            bone,
            opaque,
            buffers,
            buffers.getBuffer(opaque),
            false,
            partial,
            light,
            overlay,
            color);
        // Fixed render buffers otherwise postpone the opaque draw until after skin depth writes.
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(opaque);
        materialPass = 2;
        super.renderRecursively(
            pose,
            e,
            bone,
            type,
            buffers,
            buffers.getBuffer(type),
            false,
            partial,
            light,
            overlay,
            color);
      } finally {
        materialPass = 0;
      }
      return;
    }
    super.renderRecursively(
        pose, e, bone, type, buffers, vertices, reRender, partial, light, overlay, color);
  }

  @Override
  protected void applyRotations(
      MetabolicBody e,
      com.mojang.blaze3d.vertex.PoseStack pose,
      float age,
      float yaw,
      float partial,
      float scale) {
    // Colonies and physical body bounds use entity yaw, including a newly spawned paused host.
    if (e instanceof com.taremon.shores.fauna.ForagingBody host && (host.whale() || host.ray()))
      yaw = net.minecraft.util.Mth.rotLerp(partial, e.yRotO, e.getYRot());
    super.applyRotations(e, pose, age, yaw, partial, scale);
  }

  @Override
  public RenderType getRenderType(
      MetabolicBody e, ResourceLocation t, MultiBufferSource b, float p) {
    return e.morph() == com.taremon.shores.fauna.FaunaMorph.DEEP_SEA_CUCUMBER
            || e.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB
                && ShoreCrabAppearance.translucent(e.visualPhenotype())
            || e.morph().zooid()
            || e.baby()
                && e.morph().pelagicForaging()
                && e.morph() != com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE
                && e.morph() != com.taremon.shores.fauna.FaunaMorph.STINGRAY
        ? CreatureTranslucency.skin(t)
        : e.baby()
                && (e.morph() == com.taremon.shores.fauna.FaunaMorph.SEAHORSE
                    || e.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB)
            ? CreatureTranslucency.skin(t)
            : RenderType.entityCutoutNoCull(t);
  }

  @Override
  public void render(
      MetabolicBody e,
      float yaw,
      float partial,
      com.mojang.blaze3d.vertex.PoseStack p,
      MultiBufferSource b,
      int light) {
    if (!e.isAlive() || e instanceof com.taremon.shores.fauna.ForagingBody h && h.fullyBuried())
      return;
    var material = getRenderType(e, getTextureLocation(e), b, partial);
    if (CreatureTranslucency.isSkin(material)
        && TranslucentCreaturePass.defer(e, p, b, copy -> render(e, yaw, partial, copy, b, light)))
      return;
    p.pushPose();
    if (e instanceof com.taremon.shores.fauna.ForagingBody ray && ray.ray())
      p.translate(0, -.06 * ray.burial(), 0);
    if (e.stranding() > 0 && !(e instanceof com.taremon.shores.fauna.ForagingBody r && r.ray())) {
      p.translate(0, e.getBbWidth() * .42, 0);
      p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
    }
    super.render(e, yaw, partial, p, b, light);
    p.popPose();
    if (e instanceof com.taremon.shores.biology.ColonialHost host
        && !host.colonySockets().isEmpty())
      for (var colony :
          AttachedColonyRenderIndex.get(
              (net.minecraft.client.multiplayer.ClientLevel) e.level(), e.getId())) {
        var renderer =
            net.minecraft.client.Minecraft.getInstance()
                .getEntityRenderDispatcher()
                .getRenderer(colony);
        if (renderer instanceof CnidarianRenderer cn)
          cn.renderOnSkin(colony, e, host, yaw, partial, p, b, light);
      }
    if (e instanceof com.taremon.shores.biology.ColonialHost skin)
      SkinAlgaeRenderer.render(e, skin, yaw, partial, p, b, light);
    ReproductiveEffects.emission(e.emissionTime(), e.morph().name(), partial, p, b, light);
  }

  @Override
  public boolean shouldRender(
      MetabolicBody e,
      net.minecraft.client.renderer.culling.Frustum frustum,
      double x,
      double y,
      double z) {
    double margin = com.taremon.shores.biology.NativeFaunaAnatomy.renderMargin(e.morph(), e.baby());
    if (margin > 0)
      return e.shouldRender(x, y, z) && frustum.isVisible(e.getBoundingBox().inflate(margin));
    return super.shouldRender(e, frustum, x, y, z);
  }

  private static class Model extends GeoModel<MetabolicBody> {
    private final java.util.Map<String, ResourceLocation> resources = new java.util.HashMap<>();

    private ResourceLocation loc(String p) {
      return resources.computeIfAbsent(
          p, key -> ResourceLocation.fromNamespaceAndPath("taremon_shores", key));
    }

    private String key(MetabolicBody e) {
      return e.morph().key() + (e.baby() ? "_baby" : "");
    }

    public ResourceLocation getModelResource(MetabolicBody e) {
      if (e.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB && !e.baby())
        return loc("geo/shore_crab_p" + Math.floorMod(e.visualPhenotype(), 26) + ".geo.json");
      if (e.morph().pelagicForaging())
        return loc(
            "geo/"
                + key(e)
                + (e.morph().zooid() || !e.baby()
                    ? "_p" + Math.floorMod(e.visualPhenotype(), 26)
                    : "")
                + ".geo.json");
      return loc(
          "geo/"
              + (e.morph() == com.taremon.shores.fauna.FaunaMorph.SEAHORSE && !e.baby()
                  ? "seahorse_form_"
                      + com.taremon.shores.ecology.CnidarianAppearance.pattern(e.visualPhenotype())
                  : key(e))
              + ".geo.json");
    }

    private ResourceLocation openTextureResource(MetabolicBody e) {
      if (e.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB)
        return loc(
            "textures/entity/" + key(e) + "_p" + Math.floorMod(e.visualPhenotype(), 26) + ".png");
      if (e.morph().pelagicForaging())
        return loc(
            "textures/entity/" + key(e) + "_p" + Math.floorMod(e.visualPhenotype(), 26) + ".png");
      return loc(
          "textures/entity/"
              + (e.morph() == com.taremon.shores.fauna.FaunaMorph.SEAHORSE && !e.baby()
                  ? "seahorse_p"
                      + com.taremon.shores.ecology.CnidarianAppearance.palette(e.visualPhenotype())
                      + "_s"
                      + com.taremon.shores.ecology.CnidarianAppearance.pattern(e.visualPhenotype())
                  : key(e))
              + ".png");
    }

    public ResourceLocation getAnimationResource(MetabolicBody e) {
      return loc("animations/" + key(e) + ".animation.json");
    }

    public ResourceLocation getTextureResource(MetabolicBody e) {
      return Blink.texture(
          openTextureResource(e), e.visualAction(), e.presentationTime(0), e.getUUID().hashCode());
    }

    @Override
    public void setCustomAnimations(MetabolicBody e, long id, AnimationState<MetabolicBody> s) {
      ExpressivePose.apply(
          this,
          e.morph().name(),
          e.visualAction(),
          e.presentationTime(s.getPartialTick()),
          e.getUUID().hashCode());
      if (e instanceof com.taremon.shores.fauna.ForagingBody whale && whale.whale())
        WhaleFeedingPresentation.apply(this, whale, s.getPartialTick());
      if (e.morph() == com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE)
        getBone("baleen")
            .ifPresent(
                b ->
                    b.setHidden(
                        getBone("jaw")
                                .map(j -> !MouthPresentation.baleenVisible(j.getRotX(), e.clip()))
                                .orElse(true)
                            || e.clip().equals("death")));
      if (e instanceof com.taremon.shores.fauna.ForagingBody p && e.morph().zooid()) {
        float m = p.visualMetamorphosis(s.getPartialTick());
        for (var name : new String[] {"adult_form", "larva_form"})
          getBone(name)
              .ifPresent(
                  b -> {
                    float scale = name.equals("adult_form") ? m : 1 - m;
                    b.setScaleX(scale);
                    b.setScaleY(scale);
                    b.setScaleZ(scale);
                  });
      }
      getBone("pouch").ifPresent(b -> b.setHidden(!e.pregnant()));
      getBone("brood").ifPresent(b -> b.setHidden(!e.pregnant()));
      if (e.morph().deep()) {
        double t = e.presentationTime(s.getPartialTick());
        for (int i = 0; i < 10; i++) {
          final int n = i;
          getBone("oral_tentacle_" + i)
              .ifPresent(b -> b.setRotX((float) Math.sin(t * .12 + n * .7) * .22f));
        }
        for (int i = 0; i < 4; i++) {
          final int n = i;
          getBone("glow_dorsal_" + i)
              .ifPresent(b -> b.setRotZ((float) Math.sin(t * .07 + n) * .1f));
        }
      }
      CoordinatedPose.apply(this, e, e, s.getPartialTick(), e.speed());
    }
  }
}
