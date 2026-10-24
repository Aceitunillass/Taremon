package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.shores.entity.PorousBody;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Chunk-by-chunk growth using Minecraft's actual sponge texture. */
public final class PorousBodyRenderer extends EntityRenderer<PorousBody> {
  private static final float[] PROPAGULE = {-.125f, 0, -.125f, .125f, .25f, .125f};
  private static final int[][] CORNERS = {
    {1, 1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0},
    {0, 1, 1, 1, 1, 1, 1, 0, 1, 0, 0, 1},
    {0, 1, 0, 0, 1, 1, 0, 0, 1, 0, 0, 0},
    {1, 1, 1, 1, 1, 0, 1, 0, 0, 1, 0, 1},
    {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
    {0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0}
  };
  private static final int[][] NORMALS = {
    {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}
  };
  private static final float[] SIDE_UV = {0, 0, 1, 0, 1, 1, 0, 1},
      CAP_UV = {0, 1, 1, 1, 1, 0, 0, 0};
  private static final ResourceLocation TEXTURE =
      ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/sponge.png");
  private static final float[][] PIECES = {
    {-0.125f, 0.000f, -0.125f, 0.125f, 0.250f, 0.125f},
    {-0.375f, 0.000f, -0.125f, -0.125f, 0.250f, 0.125f},
    {0.125f, 0.000f, -0.125f, 0.375f, 0.250f, 0.125f},
    {-0.125f, 0.000f, -0.375f, 0.125f, 0.250f, -0.125f},
    {-0.125f, 0.000f, 0.125f, 0.125f, 0.250f, 0.375f},
    {-0.375f, 0.000f, -0.375f, -0.125f, 0.250f, -0.125f},
    {0.125f, 0.000f, 0.125f, 0.375f, 0.250f, 0.375f},
    {-0.375f, 0.000f, 0.125f, -0.125f, 0.250f, 0.375f},
    {0.125f, 0.000f, -0.375f, 0.375f, 0.250f, -0.125f},
    {-0.125f, 0.250f, -0.125f, 0.125f, 0.500f, 0.125f},
    {-0.375f, 0.250f, -0.125f, -0.125f, 0.500f, 0.125f},
    {-0.125f, 0.250f, -0.375f, 0.125f, 0.500f, -0.125f}
  };

  public PorousBodyRenderer(EntityRendererProvider.Context context) {
    super(context);
    shadowRadius = 0;
  }

  @Override
  public ResourceLocation getTextureLocation(PorousBody entity) {
    return TEXTURE;
  }

  @Override
  public void render(
      PorousBody entity,
      float yaw,
      float partial,
      PoseStack pose,
      MultiBufferSource buffers,
      int light) {
    if (entity.lifeMode() == 2 && !entity.skinHosted()) return;
    pose.pushPose();
    if (!entity.mobile()) {
      var face = entity.surfaceFace();
      light = SurfaceLighting.light(entity.level(), entity.position(), face, light);
      switch (face) {
        case DOWN -> pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        case NORTH -> pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
        case SOUTH -> pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
        case EAST -> pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90));
        case WEST -> pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        default -> {}
      }
    }

    VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
    if (entity.lifeMode() == 1) box(pose, vertices, PROPAGULE, light, 0);
    else {
      for (int i = 0; i < entity.stage(); i++) box(pose, vertices, PIECES[i], light, i);
      for (int i = 0; i < entity.stage(); i++)
        SpongeExpressions.pore(entity, pose, buffers, PIECES[i], i, partial, light);
    }
    pose.popPose();
    super.render(entity, yaw, partial, pose, buffers, light);
  }

  private static void box(PoseStack p, VertexConsumer v, float[] b, int light, int index) {
    float x = b[0], y = b[1], z = b[2], X = b[3], Y = b[4], Z = b[5];
    for (int i = 0; i < 6; i++) {
      float shade = i == 5 ? 1 : i == 4 ? .65f : .85f;
      float[] uv = i >= 4 ? CAP_UV : SIDE_UV;
      for (int j = 0; j < 4; j++)
        v.addVertex(
                p.last(),
                CORNERS[i][j * 3] == 0 ? x : X,
                CORNERS[i][j * 3 + 1] == 0 ? y : Y,
                CORNERS[i][j * 3 + 2] == 0 ? z : Z)
            .setColor(shade, shade, shade, 1)
            .setUv(
                (index % 4) * .25f + uv[j * 2] * .25f,
                ((index / 4 + i) % 4) * .25f + uv[j * 2 + 1] * .25f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(p.last(), NORMALS[i][0], NORMALS[i][1], NORMALS[i][2]);
    }
  }
}
