package com.taremon.shores.client;

import com.taremon.shores.entity.EggClutchEntity;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class EggClutchRenderer extends EntityRenderer<EggClutchEntity> {
  private final FaunaLarvaRenderer larva;

  private record MeshKey(int kind, int eggs, int phase, long seed, boolean carried) {}

  private final java.util.Map<
          MeshKey, java.util.List<com.taremon.shores.biology.EggClutchMesh.Face>>
      meshCache =
          new java.util.LinkedHashMap<>(32, .75f, true) {
            @Override
            protected boolean removeEldestEntry(
                java.util.Map.Entry<
                        MeshKey, java.util.List<com.taremon.shores.biology.EggClutchMesh.Face>>
                    entry) {
              return size() > 128;
            }
          };

  public EggClutchRenderer(EntityRendererProvider.Context context) {
    super(context);
    larva = new FaunaLarvaRenderer(context);
    shadowRadius = 0;
  }

  @Override
  public boolean shouldRender(
      EggClutchEntity e,
      net.minecraft.client.renderer.culling.Frustum f,
      double x,
      double y,
      double z) {
    return e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(1));
  }

  @Override
  public ResourceLocation getTextureLocation(EggClutchEntity entity) {
    return ResourceLocation.fromNamespaceAndPath(
        "taremon_shores",
        "textures/entity/eggs_"
            + (entity.kind() == 2
                ? "hermit"
                : entity.kind() == 3 ? "chonky" : entity.kind() == 8 ? "hagfish" : "gastropod")
            + ".png");
  }

  @Override
  public void render(
      EggClutchEntity entity,
      float yaw,
      float partial,
      PoseStack pose,
      MultiBufferSource buffers,
      int light) {
    if (entity.pelagic()) {
      larva.render(entity, yaw, partial, pose, buffers, light);
      return;
    }
    pose.pushPose();
    if (entity.carrierId() >= 0
        && entity.level().getEntity(entity.carrierId())
            instanceof net.minecraft.world.entity.Mob mother) {
      var o = com.taremon.shores.biology.BroodAttachment.offset(entity.kind(), mother);
      double angle =
          Math.toRadians(
              net.minecraft.util.Mth.rotLerp(partial, mother.yBodyRotO, mother.yBodyRot));
      pose.translate(
          net.minecraft.util.Mth.lerp(partial, mother.xOld, mother.getX())
              - net.minecraft.util.Mth.lerp(partial, entity.xOld, entity.getX()),
          net.minecraft.util.Mth.lerp(partial, mother.yOld, mother.getY())
              + o.y()
              - net.minecraft.util.Mth.lerp(partial, entity.yOld, entity.getY()),
          net.minecraft.util.Mth.lerp(partial, mother.zOld, mother.getZ())
              - net.minecraft.util.Mth.lerp(partial, entity.zOld, entity.getZ()));
      pose.mulPose(Axis.YP.rotation((float) -angle));
      pose.translate(0, 0, -o.z());
    }
    switch (entity.face()) {
      case 0 -> pose.mulPose(Axis.XP.rotationDegrees(180));
      case 2 -> pose.mulPose(Axis.XP.rotationDegrees(-90));
      case 3 -> pose.mulPose(Axis.XP.rotationDegrees(90));
      case 4 -> pose.mulPose(Axis.ZP.rotationDegrees(90));
      case 5 -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
      default -> {}
    }
    var vertex = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
    var key =
        new MeshKey(
            entity.kind(),
            entity.eggs(),
            Math.min(3, (int) (entity.progress() * 4)),
            entity.getUUID().getMostSignificantBits() ^ entity.getUUID().getLeastSignificantBits(),
            entity.carried());
    for (var face :
        meshCache.computeIfAbsent(
            key,
            k ->
                com.taremon.shores.biology.EggClutchMesh.faces(
                    k.kind(), k.eggs(), k.phase(), k.seed(), k.carried())))
      FlatVisuals.quad(pose, vertex, face.xyz(), face.color(), light, 1, face.uv());
    for (var sheet :
        com.taremon.shores.biology.ReproductionVisual.eggFilaments(entity.kind(), entity.eggs()))
      FlatVisuals.quad(
          pose,
          vertex,
          sheet.xyz(),
          sheet.color(),
          light,
          1,
          new float[] {0, 0, .0625f, 0, .0625f, .0625f, 0, .0625f});
    pose.popPose();
    super.render(entity, yaw, partial, pose, buffers, light);
  }
}
