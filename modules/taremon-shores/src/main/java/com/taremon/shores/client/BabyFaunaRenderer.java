package com.taremon.shores.client;

import com.taremon.shores.entity.ArticulatedBody;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Shared voxel juvenile assets rendered at exactly 1/16 block per pixel. */
public final class BabyFaunaRenderer {
  private static final ResourceLocation WHITE =
      ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

  public static void cube(
      PoseStack p, VertexConsumer out, float x, float y, float z, int rgb, int light) {
    float X = x + 1f / 16, Y = y + 1f / 16, Z = z + 1f / 16;
    float[][] faces = {
      {x, Y, z, X, Y, z, X, y, z, x, y, z},
      {X, Y, Z, x, Y, Z, x, y, Z, X, y, Z},
      {x, Y, Z, x, Y, z, x, y, z, x, y, Z},
      {X, Y, z, X, Y, Z, X, y, Z, X, y, z},
      {x, Y, Z, X, Y, Z, X, Y, z, x, Y, z},
      {x, y, z, X, y, z, X, y, Z, x, y, Z}
    };
    float[][] normals = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    for (int f = 0; f < 6; f++) {
      float shade = f == 4 ? 1 : f == 5 ? .65f : .85f;
      float red = (rgb >> 16 & 255) / 255f * shade,
          green = (rgb >> 8 & 255) / 255f * shade,
          blue = (rgb & 255) / 255f * shade;
      for (int v = 0; v < 4; v++)
        out.addVertex(p.last(), faces[f][v * 3], faces[f][v * 3 + 1], faces[f][v * 3 + 2])
            .setColor(red, green, blue, 1)
            .setUv(v == 1 || v == 2 ? 1 : 0, v >= 2 ? 1 : 0)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(p.last(), normals[f][0], normals[f][1], normals[f][2]);
    }
  }

  public static void texturedPixel(
      PoseStack p,
      VertexConsumer out,
      float x,
      float y,
      float z,
      int rgb,
      int light,
      float u,
      float v) {
    float X = x + 1f / 16, Y = y + 1f / 16, Z = z + 1f / 16;
    float[][] faces = {
      {x, Y, z, X, Y, z, X, y, z, x, y, z},
      {X, Y, Z, x, Y, Z, x, y, Z, X, y, Z},
      {x, Y, Z, x, Y, z, x, y, z, x, y, Z},
      {X, Y, z, X, Y, Z, X, y, Z, X, y, z},
      {x, Y, Z, X, Y, Z, X, Y, z, x, Y, z},
      {x, y, z, X, y, z, X, y, Z, x, y, Z}
    };
    float[][] normals = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    for (int f = 0; f < 6; f++) {
      float shade = f == 4 ? 1 : f == 5 ? .65f : .85f;
      float red = (rgb >> 16 & 255) / 255f * shade,
          green = (rgb >> 8 & 255) / 255f * shade,
          blue = (rgb & 255) / 255f * shade;
      for (int k = 0; k < 4; k++)
        out.addVertex(p.last(), faces[f][k * 3], faces[f][k * 3 + 1], faces[f][k * 3 + 2])
            .setColor(red, green, blue, 1)
            .setUv(u + (k == 1 || k == 2 ? 1f / 16 : 0), v + (k >= 2 ? 1f / 16 : 0))
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(p.last(), normals[f][0], normals[f][1], normals[f][2]);
    }
  }

  public static void plane(
      PoseStack p, VertexConsumer out, float x, float y, float z, int rgb, int light, int axis) {
    float d = 1f / 16;
    float[][] q =
        axis == 0
            ? new float[][] {{x, y, z}, {x, y + d, z}, {x, y + d, z + d}, {x, y, z + d}}
            : axis == 1
                ? new float[][] {{x, y, z}, {x, y, z + d}, {x + d, y, z + d}, {x + d, y, z}}
                : new float[][] {{x, y, z}, {x + d, y, z}, {x + d, y + d, z}, {x, y + d, z}};
    // No-cull material exposes both sides; eyes sit just outside their head face without thickness.
    if (axis == 0) x += x < 0 ? -.0001f : .0001f;
    for (int v = 0; v < 4; v++)
      out.addVertex(p.last(), axis == 0 ? x : q[v][0], q[v][1], q[v][2])
          .setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1)
          .setUv(v == 1 || v == 2 ? 1 : 0, v >= 2 ? 1 : 0)
          .setOverlay(OverlayTexture.NO_OVERLAY)
          .setLight(light)
          .setNormal(p.last(), axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0);
  }
}
