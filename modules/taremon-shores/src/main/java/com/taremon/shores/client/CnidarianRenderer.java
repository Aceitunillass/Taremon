package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.taremon.shores.ecology.CnidarianMorph;
import com.taremon.shores.entity.ModularBody;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Repeats approved native modules, one Entity per colony, no solid-voxel scaling. */
public final class CnidarianRenderer extends GeoEntityRenderer<ModularBody> {
  private final Model model;
  private int moduleSlot;
  private boolean attachedRender;

  @Override
  protected void applyRotations(
      ModularBody e, PoseStack pose, float age, float yaw, float partial, float scale) {
    if (!attachedRender) super.applyRotations(e, pose, age, yaw, partial, scale);
  }

  @Override
  public long getInstanceId(ModularBody e) {
    return com.taremon.shores.biology.CnidarianVisualModules.instanceId(e.getId(), moduleSlot);
  }

  public CnidarianRenderer(EntityRendererProvider.Context c) {
    this(c, new Model());
  }

  private CnidarianRenderer(EntityRendererProvider.Context c, Model m) {
    super(c, m);
    model = m;
    shadowRadius = 0;
  }

  public software.bernie.geckolib.util.Color getRenderColor(
      ModularBody e, float partial, int light) {
    return software.bernie.geckolib.util.Color.WHITE;
  }

  @Override
  public int getPackedOverlay(ModularBody e, float u, float partial) {
    return net.minecraft.client.renderer.texture.OverlayTexture.pack(
        net.minecraft.client.renderer.texture.OverlayTexture.u(u),
        net.minecraft.client.renderer.texture.OverlayTexture.v(e.hurtFlashing()));
  }

  public RenderType getRenderType(
      ModularBody e, ResourceLocation t, MultiBufferSource b, float partial) {
    if (model.asset(e).equals("cnidarian_planula")) return CreatureTranslucency.culledSkin(t);
    // Calcified barnacle plates and adult polyps are cutout surfaces, not transparent skin.
    boolean translucent =
        e.lifeMode() == com.taremon.shores.biology.ModularFeeding.LifeMode.MEDUSA
            || e.lifeMode() == com.taremon.shores.biology.ModularFeeding.LifeMode.PLANULA
            || e.morph() != CnidarianMorph.BARNACLE_COLONY && (e.baby() || assetIsOpal(e));
    return translucent ? CreatureTranslucency.skin(t) : RenderType.entityCutoutNoCull(t);
  }

  private boolean assetIsOpal(ModularBody e) {
    return com.taremon.shores.ecology.CnidarianAppearance.opal(
        model.asset(e), e.morph() == CnidarianMorph.JELLYFISH, e.baby());
  }

  @Override
  public boolean shouldRender(
      ModularBody e,
      net.minecraft.client.renderer.culling.Frustum f,
      double x,
      double y,
      double z) {
    return e.shouldRender(x, y, z) && f.isVisible(e.renderBounds());
  }

  public void render(
      ModularBody e, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    final int submittedLight = light;
    var material = getRenderType(e, getTextureLocation(e), b, partial);
    if (CreatureTranslucency.isSkin(material)
        && TranslucentCreaturePass.defer(
            e, p, b, copy -> render(e, yaw, partial, copy, b, submittedLight))) return;
    moduleSlot = 0;
    if (e.hosted()) return;
    if (!e.mobile())
      light =
          SurfaceLighting.light(
              e.level(),
              e.position(),
              net.minecraft.core.Direction.from3DDataValue(e.supportFace()),
              light);
    ReproductiveEffects.emission(e.emissionTime(), e.morph().name(), partial, p, b, light);
    p.pushPose();
    if (e.stranding() > 0) {
      double squash = 1 - .6 * e.stranding();
      p.translate(0, e.getBbWidth() * .35 * squash, 0);
      p.scale(1, (float) squash, 1);
      p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
    }
    if (!e.mobile()) {
      switch (net.minecraft.core.Direction.values()[e.supportFace()]) {
        case DOWN -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        case NORTH -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
        case SOUTH -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
        case EAST -> p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90));
        case WEST -> p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        default -> {}
      }
    }
    if (e.morph() != CnidarianMorph.ANEMONE && e.morph() != CnidarianMorph.BARNACLE_COLONY
        || e.lifeMode() == com.taremon.shores.biology.ModularFeeding.LifeMode.PLANULA) {
      model.override = "";
      super.render(e, yaw, partial, p, b, light);
      p.popPose();
      return;
    }
    if (e.morph() == CnidarianMorph.ANEMONE || e.morph() == CnidarianMorph.BARNACLE_COLONY)
      renderStolons(e, p, b, light);
    int index = 0;
    for (var n : e.renderNodes()) {
      moduleSlot = 1 + index++ * 2 + (e.baby() || n.maturity() < .5 ? 1 : 0);
      model.override =
          e.morph() == CnidarianMorph.BARNACLE_COLONY
              ? (e.baby() || n.maturity() < .5 ? "barnacle_baby" : "barnacle_colony")
              : e.hosted()
                  ? "cnidarian_shell_attached_polyp"
                  : e.baby() || n.maturity() < .5 ? "cnidarian_baby_polyp" : e.adultAnemoneAsset();
      p.pushPose();
      p.translate(n.dx16() / 16., n.dy16() / 16., n.dz16() / 16.);
      super.render(e, n.yawQuarter() * 90, partial, p, b, light);
      p.popPose();
    }
    model.override = "";
    p.popPose();
  }

  public void renderOnShell(
      ModularBody e,
      com.taremon.shores.entity.ShellEntity shell,
      boolean upper,
      float partial,
      PoseStack p,
      MultiBufferSource b,
      int light) {
    if (e.morph() != CnidarianMorph.BARNACLE_COLONY
        && (e.baby() || assetIsOpal(e))
        && TranslucentCreaturePass.defer(
            e, p, b, copy -> renderOnShell(e, shell, upper, partial, copy, b, light))) return;
    moduleSlot = 0;
    var sockets = e.renderShellSockets(true);
    for (int i = 0; i < sockets.size(); i++) {
      var socket =
          com.taremon.shores.biology.ShellCnidarianSurface.get(shell.kind(), sockets.get(i));
      if (!com.taremon.shores.biology.ShellCnidarianSurface.present(shell, socket)
          || socket.upper() != upper) continue;
      p.pushPose();
      p.translate(socket.point().x + .5, socket.point().y, socket.point().z + .5);
      p.mulPose(
          new org.joml.Quaternionf()
              .rotationTo(
                  0,
                  1,
                  0,
                  (float) socket.normal().x,
                  (float) socket.normal().y,
                  (float) socket.normal().z));
      boolean young =
          e.baby() || i < e.renderNodes().size() && e.renderNodes().get(i).maturity() < .5;
      moduleSlot = 64 + i * 2 + (young ? 1 : 0);
      model.override =
          e.morph() == CnidarianMorph.BARNACLE_COLONY
              ? (young ? "barnacle_baby" : "barnacle_colony")
              : "cnidarian_shell_attached_polyp";
      if (i == 0)
        ReproductiveEffects.emission(e.emissionTime(), e.morph().name(), partial, p, b, light);
      attachedRender = true;
      try {
        super.render(e, 0, partial, p, b, light);
      } finally {
        attachedRender = false;
      }
      p.popPose();
    }
    model.override = "";
    var texture =
        ResourceLocation.fromNamespaceAndPath(
            "taremon_shores",
            "textures/entity/"
                + com.taremon.shores.ecology.CnidarianAppearance.texture(
                    "cnidarian_anemone", false, false, e.visualVariant()));
    var out = b.getBuffer(RenderType.entityCutoutNoCull(texture));
    for (var id : e.renderShellSockets(false)) {
      var socket = com.taremon.shores.biology.ShellCnidarianSurface.get(shell.kind(), id);
      if (!com.taremon.shores.biology.ShellCnidarianSurface.present(shell, socket)
          || socket.upper() != upper) continue;
      var planes =
          com.taremon.shores.biology.ShellTentacleVisual.planes(
              socket,
              e.getTick(e) + (e.paused() ? 0 : partial * e.ecologicalRate()),
              e.retracted());
      for (int segment = 0; segment < planes.size(); segment++) {
        float[] uv = tentacleUv(segment);
        FlatVisuals.quad(p, out, planes.get(segment), 0xffffff, light, 1f, uv);
      }
    }
  }

  public void renderOnSkin(
      ModularBody e,
      net.minecraft.world.entity.Entity host,
      com.taremon.shores.biology.ColonialHost skin,
      float yaw,
      float partial,
      PoseStack p,
      MultiBufferSource b,
      int light) {
    final float submittedYaw = yaw;
    if (e.morph() != CnidarianMorph.BARNACLE_COLONY
        && (e.baby() || assetIsOpal(e))
        && TranslucentCreaturePass.defer(
            e, p, b, copy -> renderOnSkin(e, host, skin, submittedYaw, partial, copy, b, light)))
      return;
    yaw = net.minecraft.util.Mth.rotLerp(partial, host.yRotO, host.getYRot());
    p.pushPose();
    p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
    int index = 0;
    for (var id : e.renderSkinSockets()) {
      var socket = skin.socket(id);
      if (socket == null) continue;
      var at = skin.colonyLocalPoint(socket);
      p.pushPose();
      p.translate(at.x, at.y, at.z);
      p.mulPose(
          new org.joml.Quaternionf()
              .rotationTo(
                  0,
                  1,
                  0,
                  (float) socket.normal().x,
                  (float) socket.normal().y,
                  (float) socket.normal().z));
      boolean young =
          e.baby() || index < e.renderNodes().size() && e.renderNodes().get(index).maturity() < .5;
      moduleSlot = 128 + index++ * 2 + (young ? 1 : 0);
      model.override =
          e.morph() == CnidarianMorph.BARNACLE_COLONY
              ? (young ? "barnacle_baby" : "barnacle_colony")
              : "cnidarian_shell_attached_polyp";
      attachedRender = true;
      try {
        super.render(e, 180, partial, p, b, light);
      } finally {
        attachedRender = false;
      }
      p.popPose();
    }
    model.override = "";
    p.popPose();
  }

  private static void renderStolons(
      ModularBody e, PoseStack p, MultiBufferSource buffers, int light) {
    var texture =
        ResourceLocation.fromNamespaceAndPath(
            "taremon_shores",
            "textures/entity/"
                + (e.morph() == CnidarianMorph.BARNACLE_COLONY
                    ? "barnacle_colony_p" + Math.floorMod(e.visualVariant(), 26) + ".png"
                    : com.taremon.shores.ecology.CnidarianAppearance.texture(
                        "cnidarian_anemone", false, false, e.visualVariant())));
    var out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
    for (var v : e.renderRoots()) {
      float x = v.x() / 16f, y = v.y() / 16f, z = v.z() / 16f, d = 1 / 16f;
      int pixel = Math.floorMod(v.x() * 31 + v.z() * 7, 4);
      float atlas = e.morph() == CnidarianMorph.BARNACLE_COLONY ? 256f : 128f;
      float u = (1 + pixel) / atlas, w = 1 / atlas, U = u + 1 / atlas, W = w + 1 / atlas;
      FlatVisuals.quad(
          p,
          out,
          new float[] {x, y, z, x + d, y, z, x + d, y, z + d, x, y, z + d},
          0xffffff,
          light,
          1,
          new float[] {u, w, U, w, U, W, u, W});
    }
    float atlas = e.morph() == CnidarianMorph.BARNACLE_COLONY ? 256f : 128f;
    for (var plane : e.renderConnections())
      FlatVisuals.quad(
          p,
          out,
          plane,
          0xffffff,
          light,
          1,
          new float[] {
            1 / atlas, 1 / atlas, 2 / atlas, 1 / atlas, 2 / atlas, 2 / atlas, 1 / atlas, 2 / atlas
          });
  }

  private static float[] tentacleUv(int segment) {
    return new float[] {
      73 / 128f,
      (1 + segment * 2) / 128f,
      74 / 128f,
      (1 + segment * 2) / 128f,
      74 / 128f,
      (3 + segment * 2) / 128f,
      73 / 128f,
      (3 + segment * 2) / 128f
    };
  }

  private static final class Model extends GeoModel<ModularBody> {
    @Override
    public void handleAnimations(
        ModularBody e,
        long id,
        software.bernie.geckolib.animation.AnimationState<ModularBody> state,
        float partial) {
      super.handleAnimations(
          e,
          id,
          state,
          com.taremon.shores.biology.CnidarianVisualModules.animationPartial(
              partial, e.ecologicalRate(), e.paused()));
    }

    @Override
    public void setCustomAnimations(
        ModularBody e,
        long id,
        software.bernie.geckolib.animation.AnimationState<ModularBody> state) {
      ExpressivePose.apply(
          this,
          e.morph().name(),
          e.visualAction(),
          e.getTick(e)
              + com.taremon.shores.biology.CnidarianVisualModules.animationPartial(
                  state.getPartialTick(), e.ecologicalRate(), e.paused()),
          e.getUUID().hashCode());
      if (e.lifeMode() == com.taremon.shores.biology.ModularFeeding.LifeMode.MEDUSA
          && !e.animationClip().startsWith("metamorphosis"))
        getBone("root")
            .ifPresent(
                b -> {
                  b.setScaleX(1);
                  b.setScaleY(1);
                  b.setScaleZ(1);
                });
      if (e.morph() == CnidarianMorph.BARNACLE_COLONY
          && e.lifeMode() != com.taremon.shores.biology.ModularFeeding.LifeMode.PLANULA) {
        boolean hidden = e.retracted();
        double time =
            e.getTick(e)
                + com.taremon.shores.biology.CnidarianVisualModules.animationPartial(
                    state.getPartialTick(), e.ecologicalRate(), e.paused());
        for (var b : getAnimationProcessor().getRegisteredBones())
          if (b.getName().startsWith("cirrus_")) {
            b.setScaleX(1);
            b.setScaleY(1);
            b.setScaleZ(1);
            b.setHidden(hidden);
            b.setChildrenHidden(hidden);
            int n = Integer.parseInt(b.getName().substring(7));
            if (n >= 4)
              b.setRotX((float) Math.toRadians(18 * Math.sin(time / 44 * 2 * Math.PI + n * .8)));
          }
      }
      if (e.morph() == CnidarianMorph.BARNACLE_COLONY
          || e.emissionTime() >= 0
          || !com.taremon.shores.biology.QuietTentaclePose.active(e.visualAction())) return;
      double time =
          e.getTick(e)
              + com.taremon.shores.biology.CnidarianVisualModules.animationPartial(
                  state.getPartialTick(), e.ecologicalRate(), e.paused());
      int phase = (int) (id & 255);
      for (int i = 0; i < 36; i++) {
        final int n = i;
        String bone = i < 28 ? "tentacle_" + i : "cirrus_" + (i - 28);
        getBone(bone)
            .ifPresent(
                b -> {
                  var pose =
                      com.taremon.shores.biology.QuietTentaclePose.sample(
                          n + phase, time, e.retracted());
                  b.setRotX(pose.x());
                  b.setRotY(pose.y());
                  b.setRotZ(pose.z());
                });
      }
    }

    String override = "";

    String asset(ModularBody e) {
      return override.isEmpty() ? e.visualAsset() : override;
    }

    ResourceLocation loc(String s) {
      return ResourceLocation.fromNamespaceAndPath("taremon_shores", s);
    }

    public ResourceLocation getModelResource(ModularBody e) {
      if (asset(e).equals("cnidarian_jellyfish"))
        return loc(
            "geo/cnidarian_jellyfish_v" + Math.floorMod(e.visualVariant(), 26) + ".geo.json");
      if (e.morph() == CnidarianMorph.BARNACLE_COLONY)
        return loc(
            "geo/"
                + asset(e)
                + (asset(e).equals("barnacle_larva")
                    ? ""
                    : "_p" + Math.floorMod(e.visualVariant(), 26))
                + ".geo.json");
      return loc("geo/" + asset(e) + ".geo.json");
    }

    public ResourceLocation getAnimationResource(ModularBody e) {
      if (asset(e).equals("cnidarian_jellyfish"))
        return loc(
            "animations/cnidarian_jellyfish_v"
                + Math.floorMod(e.visualVariant(), 26)
                + ".animation.json");
      return loc(
          "animations/"
              + (asset(e).startsWith("cnidarian_anemone") ? "cnidarian_anemone" : asset(e))
              + ".animation.json");
    }

    public ResourceLocation getTextureResource(ModularBody e) {
      if (e.morph() == CnidarianMorph.BARNACLE_COLONY)
        return loc(
            "textures/entity/" + asset(e) + "_p" + Math.floorMod(e.visualVariant(), 26) + ".png");
      return loc(
          "textures/entity/"
              + com.taremon.shores.ecology.CnidarianAppearance.texture(
                  asset(e), e.morph() == CnidarianMorph.JELLYFISH, e.baby(), e.visualVariant()));
    }
  }
}
