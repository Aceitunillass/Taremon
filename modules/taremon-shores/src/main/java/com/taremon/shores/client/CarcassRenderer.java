package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.taremon.shores.entity.CarcassEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Dedicated wounded anatomy and skin, followed by species-specific hard remains. */
public final class CarcassRenderer extends GeoEntityRenderer<CarcassEntity> {
  public static void reload(net.minecraft.server.packs.resources.ResourceManager resources) {
    Model.resources = resources;
    Model.manifest = null;
  }

  private static final ResourceLocation WHITE =
      ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

  public CarcassRenderer(EntityRendererProvider.Context c) {
    super(c, new Model());
    shadowRadius = 0;
  }

  private int materialPass; // 0: ordinary/emission, 1: opaque anatomy, 2: translucent skin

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

  @Override
  public void renderRecursively(
      com.mojang.blaze3d.vertex.PoseStack pose,
      CarcassEntity e,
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
        !e.skeleton() && e.fauna().isEmpty() && JuvenileMaterials.translucent(e.morph(), e.baby());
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

  public static int deadColor(int rgb) {
    return (((rgb >> 16 & 255) * 3 + 140 * 2) / 5 << 16)
        | (((rgb >> 8 & 255) * 3 + 130 * 2) / 5 << 8)
        | ((rgb & 255) * 3 + 125 * 2) / 5;
  }

  @Override
  public RenderType getRenderType(
      CarcassEntity c, ResourceLocation texture, MultiBufferSource b, float partial) {
    if (!c.skeleton() && c.fauna().equals("cnidarian_planula"))
      return CreatureTranslucency.culledSkin(texture);
    return c.skeleton()
        ? RenderType.entityCutoutNoCull(texture)
        : (c.fauna().isEmpty() && JuvenileMaterials.translucent(c.morph(), c.baby())
                || c.fauna().equals("deep_sea_cucumber")
                || c.fauna().equals("shore_crab")
                    && ShoreCrabAppearance.translucent(c.visualPhenotype()))
            ? CreatureTranslucency.skin(texture)
            : c.baby() && c.morph() == com.taremon.shores.ecology.ShoreMorph.SEA_SLUG
                    || c.fauna().startsWith("cnidarian")
                    || c.baby() && java.util.Set.of("shore_crab", "seahorse").contains(c.fauna())
                ? CreatureTranslucency.skin(texture)
                : RenderType.entityCutoutNoCull(texture);
  }

  @Override
  public software.bernie.geckolib.util.Color getRenderColor(
      CarcassEntity c, float partial, int light) {
    return software.bernie.geckolib.util.Color.WHITE;
  }

  @Override
  public void render(
      CarcassEntity c, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    var material = getRenderType(c, getTextureLocation(c), b, partial);
    if (CreatureTranslucency.isSkin(material)
        && TranslucentCreaturePass.defer(c, p, b, copy -> render(c, yaw, partial, copy, b, light)))
      return;
    if (!c.fauna().equals("reef_echinoderm") || c.reefBranches().isEmpty()) {
      super.render(c, yaw, partial, p, b, light);
      attached(c, yaw, partial, p, b, light);
      return;
    }
    for (var u : c.reefUnits()) {
      p.pushPose();
      p.translate(u.x() * .25, u.y() * .25, u.z() * .25);
      super.render(c, yaw, partial, p, b, light);
      p.popPose();
    }
    attached(c, yaw, partial, p, b, light);
  }

  private void attached(
      CarcassEntity c, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    if (c.skeleton()) return;
    for (var colony :
        AttachedColonyRenderIndex.get(
            (net.minecraft.client.multiplayer.ClientLevel) c.level(), c.getId())) {
      var renderer =
          net.minecraft.client.Minecraft.getInstance()
              .getEntityRenderDispatcher()
              .getRenderer(colony);
      if (renderer instanceof CnidarianRenderer cn)
        cn.renderOnSkin(colony, c, c, yaw, partial, p, b, light);
    }
    SkinAlgaeRenderer.render(c, c, yaw, partial, p, b, light);
  }

  @Override
  protected void applyRotations(
      CarcassEntity c, PoseStack p, float age, float yaw, float partial, float scale) {
    var shape = c.remainsShape();
    var n = shape.normalization();
    p.mulPose(Axis.YP.rotationDegrees(180 - yaw));
    p.translate(n.x, n.y, n.z);
    p.scale((float) shape.scale(), (float) shape.scale(), (float) shape.scale());
    var t = shape.pose();
    double bake =
        !c.skeleton() && !c.baby() && c.fauna().isEmpty()
            ? com.taremon.shores.ecology.MorphFit.nativeFrame(c.morph())
            : 1;
    p.translate(t[0] * bake, t[1] * bake, t[2] * bake);
    if (t[3] != 0) p.mulPose(Axis.XP.rotationDegrees((float) t[3]));
  }

  private static class Model extends GeoModel<CarcassEntity> {
    private static java.util.Map<String, Integer> manifest;
    private static net.minecraft.server.packs.resources.ResourceManager resources;

    private static java.util.Map<String, Integer> counts() {
      if (manifest == null) {
        var parsed = new java.util.HashMap<String, Integer>();
        try (var r =
            resources == null
                ? new java.io.InputStreamReader(
                    java.util.Objects.requireNonNull(
                        Model.class.getResourceAsStream(
                            "/assets/taremon_shores/biology/remains_manifest.json")),
                    java.nio.charset.StandardCharsets.UTF_8)
                : resources.openAsReader(
                    ResourceLocation.parse("taremon_shores:biology/remains_manifest.json"))) {
          var json = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
          json.entrySet().forEach(v -> parsed.put(v.getKey(), v.getValue().getAsInt()));
          manifest = java.util.Map.copyOf(parsed);
        } catch (Exception ex) {
          throw new IllegalStateException("Cannot load resource taremon_shores:biology/remains_manifest.json", ex);
        }
      }
      return manifest;
    }

    private static String remainsKey(CarcassEntity c) {
      if (c.fauna().equals("seahorse") && !c.baby())
        return "seahorse_form_"
            + com.taremon.shores.ecology.CnidarianAppearance.pattern(c.visualPhenotype());
      if (!c.fauna().isEmpty()) return c.fauna() + (c.baby() ? "_baby" : "");
      if (c.gull()) return c.baby() ? "gull_baby" : "gull";
      return c.baby()
          ? "baby/" + com.taremon.shores.biology.BabyVisual.of(c.morph()).name()
          : c.morph().model;
    }

    private ResourceLocation loc(String p) {
      return ResourceLocation.fromNamespaceAndPath("taremon_shores", p);
    }

    @Override
    public void setCustomAnimations(
        CarcassEntity c,
        long id,
        software.bernie.geckolib.animation.AnimationState<CarcassEntity> state) {
      if (c.skeleton()) {
        String key = remainsKey(c);
        int count = counts().getOrDefault(key, 0);
        for (int i = 0; i < count; i++) {
          final int index = i;
          getBone("part_" + i)
              .ifPresent(
                  b ->
                      b.setHidden(
                          !com.taremon.shores.biology.RemainsDecay.part(
                              c.getUUID().getLeastSignificantBits(), index)));
        }
        return;
      }
      if (!c.fauna().isEmpty()) return;
      float settle = Math.min(1, (c.tickCount + state.getPartialTick()) / 12f);
      String bone =
          c.gull()
              ? "head"
              : c.morph().bivalve()
                  ? "foot"
                  : c.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB
                      ? "eyes"
                      : "head";
      getBone(bone).ifPresent(b -> b.setRotX(settle * .18f));
      if (c.gull()) {
        getBone("left_wing").ifPresent(b -> b.setRotZ(-settle * .16f));
        getBone("right_wing").ifPresent(b -> b.setRotZ(settle * .16f));
      } else if (c.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB
          || c.morph() == com.taremon.shores.ecology.ShoreMorph.CHONKY_SHRIMP) {
        getBone("left_claw").ifPresent(b -> b.setRotX(settle * .2f));
        getBone("right_claw").ifPresent(b -> b.setRotX(settle * .18f));
      }
    }

    public ResourceLocation getModelResource(CarcassEntity c) {
      return loc(com.taremon.shores.biology.RemainsGeometry.model(c));
    }

    public ResourceLocation getAnimationResource(CarcassEntity c) {
      if (!c.skeleton()
          && !c.baby()
          && c.fauna().isEmpty()
          && c.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB)
        return loc("animations/hermit_crab_body_native.animation.json");
      if (!c.skeleton() && c.fauna().equals("cnidarian_jellyfish"))
        return loc(
            "animations/cnidarian_jellyfish_v"
                + Math.floorMod(c.visualPhenotype() % 32, 26)
                + ".animation.json");
      if (c.skeleton()
          || c.fauna().equals("boring_sponge")
          || java.util.Set.of("macroalgae_propagule", "coral_planula").contains(c.fauna()))
        return loc("animations/remains.animation.json");
      if (!c.fauna().isEmpty()) return loc("animations/" + c.fauna() + ".animation.json");
      return loc(
          !c.gull() && c.baby()
              ? "animations/baby.animation.json"
              : "animations/" + (c.gull() ? "gull" : c.morph().model) + ".animation.json");
    }

    public ResourceLocation getTextureResource(CarcassEntity c) {
      if (!c.skeleton() && c.fauna().equals("reef_echinoderm"))
        return loc(
            "textures/entity/carcass/reef_echinoderm"
                + (c.baby() ? "_baby" : "")
                + "_p"
                + Math.floorMod(c.visualPhenotype(), 26)
                + ".png");
      if (!c.skeleton() && c.fauna().equals("shore_crab"))
        return loc(
            "textures/entity/carcass/shore_crab"
                + (c.baby() ? "_baby" : "")
                + "_p"
                + Math.floorMod(c.visualPhenotype() % 32, 26)
                + ".png");
      if (!c.skeleton()
          && c.fauna().isEmpty()
          && c.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB)
        return loc(
            "textures/entity/carcass/"
                + (c.baby() ? "baby/hermit_crab" : "hermit_crab")
                + "_p"
                + Math.floorMod(c.visualPhenotype() % 32, 26)
                + ".png");
      if (!c.skeleton() && c.nativeFaunaGeometry())
        return loc(
            "textures/entity/carcass/"
                + c.fauna()
                + (c.baby() ? "_baby" : "")
                + "_p"
                + Math.floorMod(c.visualPhenotype() % 32, 26)
                + ".png");
      if (c.skeleton())
        return loc(
            com.taremon.shores.biology.NativeFaunaAnatomy.hasOwnRemainsAtlas(remainsKey(c))
                ? "textures/entity/remains/" + remainsKey(c) + ".png"
                : "textures/entity/remains.png");
      if (java.util.Set.of("macroalgae_propagule", "coral_planula").contains(c.fauna()))
        return loc("textures/block/" + c.fauna() + ".png");
      if (!c.gull()
          && c.fauna().isEmpty()
          && c.morph() == com.taremon.shores.ecology.ShoreMorph.SEA_SLUG)
        return loc(
            "textures/entity/carcass/"
                + (c.baby() ? "baby/" : "")
                + "sea_slug_p"
                + com.taremon.shores.ecology.CnidarianAppearance.palette(c.visualPhenotype())
                + "_s"
                + com.taremon.shores.ecology.CnidarianAppearance.pattern(c.visualPhenotype())
                + ".png");
      if (c.fauna().equals("seahorse") && !c.baby())
        return loc(
            "textures/entity/carcass/seahorse_p"
                + com.taremon.shores.ecology.CnidarianAppearance.palette(c.visualPhenotype())
                + "_s"
                + com.taremon.shores.ecology.CnidarianAppearance.pattern(c.visualPhenotype())
                + ".png");
      if (c.fauna().startsWith("cnidarian"))
        return loc(
            "textures/entity/carcass/"
                + com.taremon.shores.ecology.CnidarianAppearance.texture(
                    c.fauna(),
                    c.fauna().equals("cnidarian_jellyfish") || c.visualPhenotype() >= 32,
                    c.visualPhenotype() >= 32,
                    c.visualPhenotype() % 32));
      if (!c.fauna().isEmpty())
        return loc("textures/entity/carcass/" + c.fauna() + (c.baby() ? "_baby" : "") + ".png");
      if (!c.gull() && c.baby())
        return loc(
            com.taremon.shores.biology.BabyVisual.skin(c.morph(), true, c.visualPhenotype()));
      return loc(
          "textures/entity/carcass/"
              + (c.gull()
                  ? (c.baby() ? "gull_baby" : "gull")
                  : c.morph().name().toLowerCase(java.util.Locale.ROOT))
              + ".png");
    }
  }
}
