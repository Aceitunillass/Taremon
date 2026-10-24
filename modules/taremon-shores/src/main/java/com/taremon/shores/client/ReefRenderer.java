package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.reef.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Native quarter-block modules; independent animated rigs, structural and symbiont colors remain
 * separate.
 */
public final class ReefRenderer extends GeoEntityRenderer<ReefEchinodermEntity> {
  private int materialPass;
  private int module;
  private net.minecraft.client.renderer.culling.Frustum frustum;

  public ReefRenderer(EntityRendererProvider.Context c) {
    super(c, new Model());
    shadowRadius = 0;
  }

  @Override
  public long getInstanceId(ReefEchinodermEntity e) {
    return CnidarianVisualModules.instanceId(e.getId(), module);
  }

  @Override
  public boolean shouldRender(
      ReefEchinodermEntity e,
      net.minecraft.client.renderer.culling.Frustum f,
      double x,
      double y,
      double z) {
    frustum = f;
    return e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(.65));
  }

  @Override
  public RenderType getRenderType(
      ReefEchinodermEntity e, ResourceLocation t, MultiBufferSource b, float p) {
    return e.baby() ? CreatureTranslucency.skin(t) : RenderType.entityCutoutNoCull(t);
  }

  public void render(
      ReefEchinodermEntity e,
      float yaw,
      float partial,
      PoseStack p,
      MultiBufferSource b,
      int light) {
    var material = getRenderType(e, getTextureLocation(e), b, partial);
    if (CreatureTranslucency.isSkin(material)
        && TranslucentCreaturePass.defer(e, p, b, copy -> render(e, yaw, partial, copy, b, light)))
      return;
    module = 0;
    int index = 0;
    var camera =
        net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    for (var u : e.baby() ? java.util.List.of(new CoralShape.Unit(0, 0, 0)) : e.branches()) {
      int id = index++;
      if (frustum != null && !frustum.isVisible(e.unitBounds(u, .65))) continue;
      module = id;
      p.pushPose();
      var offset =
          e.local(new net.minecraft.world.phys.Vec3(u.x() * .25, u.y() * .25, u.z() * .25));
      p.translate(offset.x, offset.y, offset.z);
      switch (e.baby()
          ? net.minecraft.core.Direction.UP
          : net.minecraft.core.Direction.from3DDataValue(e.supportFace())) {
        case DOWN -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        case NORTH -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
        case SOUTH -> p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
        case EAST -> p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90));
        case WEST -> p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        default -> {}
      }
      super.render(e, yaw, partial, p, b, light);
      TranslucentCreaturePass.noteReefModule();
      p.popPose();
    }
    for (var colony :
        AttachedColonyRenderIndex.get(
            (net.minecraft.client.multiplayer.ClientLevel) e.level(), e.getId())) {
      var renderer =
          net.minecraft.client.Minecraft.getInstance()
              .getEntityRenderDispatcher()
              .getRenderer(colony);
      if (renderer instanceof CnidarianRenderer cn)
        cn.renderOnSkin(colony, e, e, yaw, partial, p, b, light);
    }
    ReproductiveEffects.emission(e.emissionTime(), "REEF_ECHINODERM", partial, p, b, light);
  }

  @Override
  public void renderCubesOfBone(
      PoseStack p, GeoBone bone, VertexConsumer vertices, int light, int overlay, int color) {
    boolean organ = bone.getName().startsWith("organs_");
    if (materialPass == 1 && !organ || materialPass == 2 && organ) return;
    super.renderCubesOfBone(p, bone, vertices, light, overlay, color);
  }

  @Override
  public void renderRecursively(
      PoseStack p,
      ReefEchinodermEntity e,
      GeoBone bone,
      RenderType type,
      MultiBufferSource buffers,
      VertexConsumer vertices,
      boolean rerender,
      float partial,
      int light,
      int overlay,
      int color) {
    if (e.baby() && !rerender && materialPass == 0 && bone.getParent() == null) {
      var opaque = RenderType.entityCutoutNoCull(getTextureLocation(e));
      try {
        materialPass = 1;
        super.renderRecursively(
            p,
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
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(opaque);
        materialPass = 2;
        super.renderRecursively(
            p,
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
    if (!e.baby() && (bone.getName().startsWith("tentacle") || bone.getName().startsWith("pinna")))
      color = ReefSymbiosis.modulation(e.symbiontColor(), e.pigment());
    super.renderRecursively(
        p, e, bone, type, buffers, vertices, rerender, partial, light, overlay, color);
  }

  private static final class Model extends GeoModel<ReefEchinodermEntity> {
    private final java.util.Map<ReefEchinodermEntity, java.util.Map<Long, FrozenGeoPose>> frozen =
        new java.util.WeakHashMap<>();
    private final java.util.Map<GeoBone, StablePoseOffset.Pose> offsets =
        new java.util.WeakHashMap<>();
    private final java.util.Map<ReefEchinodermEntity, Double> times = new java.util.WeakHashMap<>();

    @Override
    public void handleAnimations(
        ReefEchinodermEntity e,
        long id,
        AnimationState<ReefEchinodermEntity> state,
        float partial) {
      boolean paused = net.minecraft.client.Minecraft.getInstance().isPaused() || e.speed() == 0;
      super.handleAnimations(e, id, state, paused ? 0 : partial);
      if (paused) {
        var saved =
            frozen
                .computeIfAbsent(e, key -> new java.util.HashMap<>())
                .computeIfAbsent(id, key -> new FrozenGeoPose());
        var bones = getAnimationProcessor().getRegisteredBones();
        if (!saved.restore(bones)) saved.capture(bones);
      }
    }

    private ResourceLocation loc(String p) {
      return ResourceLocation.fromNamespaceAndPath("taremon_shores", p);
    }

    private String key(ReefEchinodermEntity e) {
      return "reef_echinoderm" + (e.baby() ? "_baby" : "");
    }

    public ResourceLocation getModelResource(ReefEchinodermEntity e) {
      return loc("geo/" + key(e) + "_p" + Math.floorMod(e.visualPhenotype(), 26) + ".geo.json");
    }

    public ResourceLocation getTextureResource(ReefEchinodermEntity e) {
      return loc(
          "textures/entity/" + key(e) + "_p" + Math.floorMod(e.visualPhenotype(), 26) + ".png");
    }

    public ResourceLocation getAnimationResource(ReefEchinodermEntity e) {
      return loc(
          "animations/"
              + key(e)
              + "_p"
              + Math.floorMod(e.visualPhenotype(), 26)
              + ".animation.json");
    }

    @Override
    public void setCustomAnimations(
        ReefEchinodermEntity e, long id, AnimationState<ReefEchinodermEntity> s) {
      boolean paused = net.minecraft.client.Minecraft.getInstance().isPaused() || e.speed() == 0;
      var saved =
          frozen
              .computeIfAbsent(e, key -> new java.util.HashMap<>())
              .computeIfAbsent(id, key -> new FrozenGeoPose());
      var bones = getAnimationProcessor().getRegisteredBones();
      if (paused && saved.restore(bones)) return;
      double time =
          paused
              ? times.getOrDefault(e, e.presentationTime(0))
              : e.presentationTime(s.getPartialTick());
      if (!paused) times.put(e, time);
      for (int i = 0; i < 16; i++) {
        final int n = i;
        getBone("tentacle_" + i)
            .ifPresent(
                b -> {
                  double phase = time * .025 + n * .83 + (id % 31) * .13;
                  double rhythm = .015 + .01 * Math.floorMod(e.visualPhenotype(), 4);
                  float retract = e.visualAction().equals("REEF_RETRACT") ? 1 : 0;
                  var pose =
                      StablePoseOffset.next(
                          b.getRotX(),
                          b.getRotZ(),
                          offsets.get(b),
                          (float)
                                  (Math.sin(phase) * rhythm
                                      + Math.max(-.28, Math.min(.28, e.flowZ() * 3)))
                              * (1 - retract),
                          (float)
                                  (Math.cos(phase * .81) * rhythm
                                      - Math.max(-.28, Math.min(.28, e.flowX() * 3)))
                              * (1 - retract));
                  b.setRotX(pose.x());
                  b.setRotZ(pose.z());
                  offsets.put(b, pose);
                });
      }
      saved.capture(bones);
    }
  }
}
