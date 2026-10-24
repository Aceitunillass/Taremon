package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.shores.entity.PorousBody;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Chunk-by-chunk growth using Minecraft's actual sponge texture. */
public final class ReferencePorousBodyRenderer3244 extends EntityRenderer<PorousBody> {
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

  public ReferencePorousBodyRenderer3244(EntityRendererProvider.Context context) {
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
    if (entity.lifeMode() == 2) return;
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
    if (entity.lifeMode() == 1)
      box(pose, vertices, new float[] {-.125f, 0, -.125f, .125f, .25f, .125f}, light, 0);
    else for (int i = 0; i < entity.stage(); i++) box(pose, vertices, PIECES[i], light, i);
    pose.popPose();
    super.render(entity, yaw, partial, pose, buffers, light);
  }

  private static void box(PoseStack p, VertexConsumer v, float[] b, int light, int index) {
    float x = b[0], y = b[1], z = b[2], X = b[3], Y = b[4], Z = b[5];
    float[][][] faces = {
      {{X, Y, z}, {x, Y, z}, {x, y, z}, {X, y, z}},
      {{x, Y, Z}, {X, Y, Z}, {X, y, Z}, {x, y, Z}},
      {{x, Y, z}, {x, Y, Z}, {x, y, Z}, {x, y, z}},
      {{X, Y, Z}, {X, Y, z}, {X, y, z}, {X, y, Z}},
      {{x, y, z}, {X, y, z}, {X, y, Z}, {x, y, Z}},
      {{x, Y, Z}, {X, Y, Z}, {X, Y, z}, {x, Y, z}}
    };
    int[][] normals = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
    for (int i = 0; i < 6; i++) {
      float shade = i == 5 ? 1 : i == 4 ? .65f : .85f;
      float[] uv =
          i >= 4 ? new float[] {0, 1, 1, 1, 1, 0, 0, 0} : new float[] {0, 0, 1, 0, 1, 1, 0, 1};
      for (int j = 0; j < 4; j++)
        v.addVertex(p.last(), faces[i][j][0], faces[i][j][1], faces[i][j][2])
            .setColor(shade, shade, shade, 1)
            .setUv(
                (index % 4) * .25f + uv[j * 2] * .25f,
                ((index / 4 + i) % 4) * .25f + uv[j * 2 + 1] * .25f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(p.last(), normals[i][0], normals[i][1], normals[i][2]);
    }
  }
}
