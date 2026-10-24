package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.taremon.shores.ecology.MorphFit;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.entity.ArticulatedBody;
import java.util.Set;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class CreatureRenderer extends GeoEntityRenderer<ArticulatedBody> {
  public CreatureRenderer(EntityRendererProvider.Context c) {
    super(c, new Model());
    shadowRadius = 0;
  }

  @Override
  public void render(
      ArticulatedBody e, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    var material = getRenderType(e, getTextureLocation(e), b, partial);
    var gate = JuvenileMaterials.translucent(e.morph(), e.babyVisual()) ? new MaterialFrame() : null;
    if (gate != null
        && TranslucentCreaturePass.defer(e, p, b,
            copy -> renderMaterialPass(e, yaw, partial, copy, b, light, 1, gate),
            copy -> renderMaterialPass(e, yaw, partial, copy, b, light, 2, gate))) return;
    if (CreatureTranslucency.isSkin(material)
        && TranslucentCreaturePass.defer(e, p, b, copy -> render(e, yaw, partial, copy, b, light)))
      return;
    if (!e.isAlive()) return;
    super.render(e, yaw, partial, p, b, light);
    ReproductiveEffects.render(e, partial, p, b, light);
  }

  private int materialPass; // 0: ordinary/emission, 1: opaque anatomy, 2: translucent skin
  private static final class MaterialFrame {
    boolean allowed;
    PoseStack eventPose;
  }
  private MaterialFrame materialFrame;

  private void renderMaterialPass(ArticulatedBody e, float yaw, float partial, PoseStack pose,
      MultiBufferSource buffers, int light, int pass, MaterialFrame frame) {
    if (!e.isAlive()) return;
    int previousPass = materialPass;
    var previousFrame = materialFrame;
    try {
      materialPass = pass;
      materialFrame = frame;
      super.render(e, yaw, partial, pose, buffers, light);
      if (pass == 2) ReproductiveEffects.render(e, partial, pose, buffers, light);
    } finally {
      materialPass = previousPass;
      materialFrame = previousFrame;
    }
  }

  @Override
  public boolean firePreRenderEvent(PoseStack pose,
      software.bernie.geckolib.cache.object.BakedGeoModel model, MultiBufferSource buffers,
      float partial, int light) {
    if (materialPass == 2) {
      if (materialFrame.allowed) {
        pose.setIdentity();
        pose.mulPose(materialFrame.eventPose.last().pose());
        pose.last().normal().set(materialFrame.eventPose.last().normal());
      }
      return materialFrame.allowed;
    }
    boolean allowed = super.firePreRenderEvent(pose, model, buffers, partial, light);
    if (materialPass == 1) {
      materialFrame.allowed = allowed;
      if (allowed) materialFrame.eventPose = TranslucentCreaturePass.snapshot(pose);
    }
    return allowed;
  }

  @Override
  public void firePostRenderEvent(PoseStack pose,
      software.bernie.geckolib.cache.object.BakedGeoModel model, MultiBufferSource buffers,
      float partial, int light) {
    if (materialPass != 1) super.firePostRenderEvent(pose, model, buffers, partial, light);
  }

  @Override
  public java.util.List<software.bernie.geckolib.renderer.layer.GeoRenderLayer<ArticulatedBody>> getRenderLayers() {
    return materialPass == 1 ? java.util.List.of() : super.getRenderLayers();
  }

  @Override
  public void renderFinal(PoseStack pose, ArticulatedBody e,
      software.bernie.geckolib.cache.object.BakedGeoModel model, MultiBufferSource buffers,
      com.mojang.blaze3d.vertex.VertexConsumer vertices, float partial, int light, int overlay,
      int color) {
    // Nametags and leashes belong to the final skin pass, not the opaque anatomical prepass.
    if (materialPass != 1)
      super.renderFinal(pose, e, model, buffers, vertices, partial, light, overlay, color);
  }

  private static boolean opaqueBone(String name) {
    return JuvenileMaterials.opaqueBone(name);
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

  static RenderType bivalveSurface(String bone, ResourceLocation texture) {
    return bone.equals("body") || bone.equals("face")
        ? RenderType.entityCutout(texture)
        : RenderType.entityCutoutNoCull(texture);
  }

  @Override
  public void renderRecursively(
      com.mojang.blaze3d.vertex.PoseStack pose,
      ArticulatedBody e,
      software.bernie.geckolib.cache.object.GeoBone bone,
      RenderType type,
      MultiBufferSource buffers,
      com.mojang.blaze3d.vertex.VertexConsumer vertices,
      boolean reRender,
      float partial,
      int light,
      int overlay,
      int color) {
    // Cull the back faces of volume cores at a shared calcified boundary. Thin organs stay double
    // sided.
    // This changes the buffer per bone, without traversing or drawing the model a second time.
    if (!reRender && materialPass == 0 && !e.babyVisual() && e.morph().bivalve()) {
      var surface = bivalveSurface(bone.getName(), getTextureLocation(e));
      super.renderRecursively(
          pose,
          e,
          bone,
          surface,
          buffers,
          buffers.getBuffer(surface),
          false,
          partial,
          light,
          overlay,
          color);
      return;
    }
    boolean split = JuvenileMaterials.translucent(e.morph(), e.babyVisual());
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

  private boolean debugSelected(ArticulatedBody e) {
    var s = InspectorScreen.snapshot;
    return InspectorScreen.overlay
        && s.has("selected")
        && s.getAsJsonObject("selected").has("uuid")
        && s.getAsJsonObject("selected").get("uuid").getAsString().equals(e.getUUID().toString());
  }

  @Override
  public boolean shouldShowName(ArticulatedBody e) {
    return debugSelected(e) || super.shouldShowName(e);
  }

  @Override
  protected void renderNameTag(
      ArticulatedBody e,
      Component text,
      PoseStack p,
      MultiBufferSource b,
      int light,
      float partial) {
    super.renderNameTag(
        e,
        debugSelected(e) ? Component.literal(e.state() + " / " + e.animation()) : text,
        p,
        b,
        light,
        partial);
  }

  @Override
  protected void applyRotations(
      ArticulatedBody e, PoseStack p, float age, float yaw, float partial, float scale) {
    super.applyRotations(e, p, age, yaw, partial, scale);
    if (e.babyVisual()) {
      p.translate(0, -e.burialDepth(), 0);
      return;
    }
    MorphFit fit = MorphFit.of(e.morph());
    p.translate(0, -e.burialDepth(), 0);
    ShellPose.upright(e, p, partial);
    BivalveAssemblyMotion.apply(e, p, partial);
    float nativeBake = MorphFit.nativeFrame(e.morph());
    p.translate(-.5 * nativeBake, fit.bodyY() * nativeBake, fit.bodyZ() * nativeBake);
  }

  @Override
  public RenderType getRenderType(
      ArticulatedBody e, ResourceLocation t, MultiBufferSource b, float partial) {
    if (materialPass == 1) return RenderType.entityCutoutNoCull(t);
    return e.morph() == ShoreMorph.SEA_SLUG
            || JuvenileMaterials.translucent(e.morph(), e.babyVisual())
        ? CreatureTranslucency.skin(t)
        : RenderType.entityCutoutNoCull(t);
  }

  private static class Model extends GeoModel<ArticulatedBody> {
    private ResourceLocation loc(String p) {
      return ResourceLocation.fromNamespaceAndPath("taremon_shores", p);
    }

    public ResourceLocation getModelResource(ArticulatedBody e) {
      if (e.morph() == ShoreMorph.HERMIT_CRAB && !e.babyVisual())
        return loc("geo/hermit_crab_body_p" + Math.floorMod(e.visualPhenotype(), 26) + ".geo.json");
      return loc(com.taremon.shores.biology.BabyVisual.model(e.morph(), e.babyVisual(), false));
    }

    public ResourceLocation getAnimationResource(ArticulatedBody e) {
      if (e.morph() == ShoreMorph.HERMIT_CRAB && !e.babyVisual())
        return loc("animations/hermit_crab_body_native.animation.json");
      return loc(
          e.babyVisual()
              ? "animations/baby.animation.json"
              : "animations/" + e.morph().model + ".animation.json");
    }

    private ResourceLocation openTextureResource(ArticulatedBody e) {
      if (e.morph() == ShoreMorph.HERMIT_CRAB)
        return loc(
            "textures/entity/"
                + (e.babyVisual() ? "baby/hermit_crab" : "hermit_crab_body")
                + "_p"
                + Math.floorMod(e.visualPhenotype(), 26)
                + ".png");
      if (e.morph() == ShoreMorph.SEA_SLUG)
        return loc(
            "textures/entity/"
                + (e.babyVisual() ? "baby/sea_slug" : "sea_slug_body")
                + "_p"
                + com.taremon.shores.ecology.CnidarianAppearance.palette(e.visualPhenotype())
                + "_s"
                + com.taremon.shores.ecology.CnidarianAppearance.pattern(e.visualPhenotype())
                + ".png");
      if (e.babyVisual())
        return loc(
            com.taremon.shores.biology.BabyVisual.skin(e.morph(), false, e.visualPhenotype()));
      return loc(
          "textures/entity/"
              + (e.morph().bivalve()
                  ? ((e.morph() == ShoreMorph.RAZOR_LIMPET
                          ? "razor_limpet_body_"
                          : e.morph() == ShoreMorph.MUSSEL || e.morph() == ShoreMorph.URCHIN
                              ? "bivalve_orange_"
                              : "bivalve_body_")
                      + (e.gaping() ? "gape" : "cirri"))
                  : e.morph().model)
              + ".png");
    }

    public ResourceLocation getTextureResource(ArticulatedBody e) {
      return Blink.texture(openTextureResource(e), e.state(), e.visualTime, e.getUUID().hashCode());
    }

    @Override
    public void setCustomAnimations(
        ArticulatedBody e, long id, AnimationState<ArticulatedBody> state) {
      if (JuvenileMaterials.translucent(e.morph(), e.babyVisual()))
        BabyPose.resetBones(getAnimationProcessor().getRegisteredBones());
      if (!e.babyVisual())
        ExpressivePose.apply(
            this,
            e.morph().name(),
            e.state(),
            e.visualTime + state.getPartialTick() * e.simulationSpeed(),
            e.getUUID().hashCode());

      if (e.morph() == ShoreMorph.SEA_SLUG) {
        double time = e.visualTime + state.getPartialTick() * e.simulationSpeed();
        boolean sleep =
            java.util.Set.of("REST", "RECOVER", "BABY_REST", "LARVAL_REST").contains(e.state());
        for (int i = 0; i < 12; i++) {
          final int n = i;
          getBone("cerata_" + i)
              .ifPresent(
                  b -> {
                    b.setRotX((float) Math.sin(time * .10 + n * .83) * (sleep ? .04f : .28f));
                    b.setRotZ((float) Math.cos(time * .075 + n * .71) * (sleep ? .03f : .22f));
                  });
        }
      }
      if (e.morph() == ShoreMorph.SEA_SLUG) {
        double t = e.visualTime + state.getPartialTick() * e.simulationSpeed();
        boolean moving =
            !com.taremon.shores.biology.RestingMotion.quiet(e.state())
                && e.getDeltaMovement().lengthSqr() > .00001
                && !e.paused();
        boolean swimming =
            moving
                && e.isInWater()
                && e.currentLocomotionMode()
                    == com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC;
        for (int i = 0; i < 20; i++) {
          final int n = i;
          getBone("mantle_" + i)
              .ifPresent(
                  b -> {
                    double phase = t * (swimming ? .24 : .12) + (n / 2) * .65 + (n % 2) * Math.PI;
                    float amp = swimming ? .60f : moving ? .14f : 0;
                    b.setRotX((float) Math.sin(phase) * amp);
                    b.setRotZ((float) Math.cos(phase) * amp * .35f);
                  });
        }
      }
      if (e.babyVisual()) {
        for (var entry :
            BabyPose.at(
                    e.morph(),
                    e.activeVisualCue() == com.taremon.shores.ecology.AnimationCue.STARTLE
                            && !com.taremon.shores.ecology.AnimationCue.sheltered(e.state())
                        ? "STARTLE"
                        : e.state(),
                    e.activeVisualCue() == com.taremon.shores.ecology.AnimationCue.STARTLE
                        ? e.visualCueAge(state.getPartialTick())
                        : e.visualTime + state.getPartialTick() * e.simulationSpeed(),
                    !com.taremon.shores.biology.RestingMotion.quiet(e.state())
                        && e.getDeltaMovement().horizontalDistanceSqr() > .00001,
                    e.paused(),
                    e.babyDevelopment() >= .15f)
                .entrySet())
          getBone(entry.getKey())
              .ifPresent(
                  b -> {
                    var a = entry.getValue();
                    b.setRotX(a.x());
                    b.setRotY(a.y());
                    b.setRotZ(a.z());
                    b.setPosY(a.offsetY());
                    b.setHidden(a.hidden());
                    if (JuvenileMaterials.translucent(e.morph(), true))
                      b.setChildrenHidden(a.hidden());
                  });
        getBone("veil")
            .ifPresent(
                b -> {
                  if (e.state().equals("BURIED_FILTERING")) {
                    b.setRotX(-(float) Math.PI / 2);
                    b.setPosY(
                        (float)
                            com.taremon.shores.ecology.BurrowPose.babySurfaceCirriY(
                                e.burialDepth()));
                  }
                });
        ExpressivePose.applyBaby(
            this,
            e.morph().name(),
            e.state(),
            e.visualTime + state.getPartialTick() * e.simulationSpeed(),
            e.getUUID().hashCode());
        CoordinatedPose.apply(this, e, e, state.getPartialTick(), e.simulationSpeed());
        return;
      }
      getBone("root")
          .ifPresent(
              b -> {
                boolean hidden =
                    e.completeShellVisual()
                        && com.taremon.shores.ecology.ShelteredRest.hidden(e.state());
                b.setHidden(hidden);
                b.setChildrenHidden(hidden);
              });
      if (e.activeVisualCue() == com.taremon.shores.ecology.AnimationCue.SENSORY
          && com.taremon.shores.ecology.AnimationCue.quiet(e.state())) {
        float yaw =
            (float)
                Math.toRadians(
                    net.minecraft.util.Mth.clamp(
                        net.minecraft.util.Mth.wrapDegrees(e.yHeadRot - e.yBodyRot), -20, 20));
        String[] organs =
            e.morph().shrimp()
                ? new String[] {"left_antenna", "right_antenna"}
                : e.morph().bivalve()
                    ? new String[] {"left_feeler", "right_feeler"}
                    : new String[] {"left_eye_unit", "right_eye_unit"};
        for (String name : organs) getBone(name).ifPresent(b -> b.setRotY(b.getRotY() + yaw));
      }
      if (e.morph().bivalve()) {
        boolean razor = e.morph() == ShoreMorph.RAZOR_LIMPET;
        boolean show =
            Set.of(
                        "FILTERING",
                        "BUILD_SHELL",
                        "BURIED_FILTERING",
                        "CURIOUS_OPEN",
                        "FOODLESS_GAPE",
                        "COURTSHIP",
                        "RECEPTIVE",
                        "INSEMINATED",
                        "LAY_BROOD")
                    .contains(e.state())
                || razor && e.state().equals("FILTERING");
        MorphFit fit = MorphFit.of(e.morph());
        getBone("cirri")
            .ifPresent(
                b -> {
                  b.setHidden(!show);
                  b.setChildrenHidden(!show);
                  if (e.state().equals("BURIED_FILTERING")) {
                    b.setRotX(
                        com.taremon.shores.ecology.BurrowPose.cirriRotation(
                            e.state(), b.getRotX()));
                    b.setPosY(
                        (float)
                            com.taremon.shores.ecology.BurrowPose.surfaceCirriY(
                                e.burialDepth(),
                                1,
                                getBone("soft_body")
                                    .map(bone -> (double) bone.getScaleY())
                                    .orElse(1.),
                                fit.bodyY() * MorphFit.nativeFrame(e.morph())));
                    b.setPosZ(0);
                  } else {
                    b.setPosY(e.animation().equals("filter_cirri") ? -.65f : 0);
                    if (!razor
                        && Set.of(
                                "filter_cirri",
                                "curious_open",
                                "foodless_gape",
                                "courtship",
                                "lay_brood")
                            .contains(e.animation())) {
                      b.setRotX(-(float) Math.PI / 2);
                      b.setPosZ(-3);
                    }
                  }
                });

        for (String name : new String[] {"body", "face"})
          getBone(name).ifPresent(b -> b.setScaleY(1f));
        getBone("foot")
            .ifPresent(
                b -> {
                  float f = 1f;
                  b.setScaleX(f);
                  b.setScaleZ(f);
                });
        getBone("foot").ifPresent(b -> b.setHidden(false));
        getBone("fringe").ifPresent(b -> b.setHidden(razor || e.morph() == ShoreMorph.URCHIN));
      }

      if (BivalveAssemblyMotion.active(e))
        getBone("soft_body")
            .ifPresent(
                b -> {
                  b.setRotX(0);
                  b.setRotY(0);
                  b.setRotZ(0);
                  b.setPosY(BivalveAssemblyMotion.containedY(e.morph(), b.getPosY()));
                  b.setPosZ(BivalveAssemblyMotion.containedZ(e.morph(), b.getPosZ()));
                });
      CoordinatedPose.apply(this, e, e, state.getPartialTick(), e.simulationSpeed());
    }
  }
}
