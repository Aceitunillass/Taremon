package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.resources.ResourceLocation;

/** World anchored decorative satellites. No entities, physics or ecological light. */
public final class OrbitRenderer {
  private static final ResourceLocation MOON =
      ResourceLocation.fromNamespaceAndPath(
          "anchorlib_environment", "textures/block/tidal_moon.png");
  private static final ResourceLocation[] ROCK = {
    ResourceLocation.fromNamespaceAndPath(
        "anchorlib_environment", "textures/block/meteor_copper_iron.png"),
    ResourceLocation.fromNamespaceAndPath(
        "anchorlib_environment", "textures/block/meteor_lunar_gold.png")
  };

  public static void render(
      LocalSunBlockEntity sun, float partial, PoseStack p, MultiBufferSource buffers) {
    var view = LocalSkyController.environment(sun.getBlockPos().asLong());
    double elapsed = LocalSkyController.elapsed(partial);
    if (view == null || view.fade(elapsed) < .001) return;
    double tilt = Math.toRadians(18), clock = view.clock(elapsed);
    var moon = SquareOrbit.point(view.moonAngle(elapsed) / (2 * Math.PI), 1.2);
    double mx = moon.x(), my = moon.z() * Math.sin(tilt), mz = moon.z() * Math.cos(tilt);
    float alpha = (float) view.fade(elapsed);
    p.pushPose();
    p.translate(.5 + mx, .5 + my, .5 + mz);
    cube(p, buffers, MOON, .125f, alpha, .92f, .95f, 1);
    p.popPose();
    for (int i = 0; i < 2; i++) {
      double weight = SquareOrbit.moonWeight(view.sun(), i, clock),
          radius = (.65 + i * .22) * (1 - weight) + (.32 + i * .1) * weight;
      var offset = SquareOrbit.point(clock / (760 + i * 280) + i * .5, radius);
      p.pushPose();
      p.translate(
          .5 + mx * weight + offset.x(),
          .5 + my * weight + .12 + i * .12,
          .5 + mz * weight + offset.z());
      var voxels = PlanetoidModel.voxels(i);
      for (var voxel : voxels) {
        p.pushPose();
        p.translate(voxel.x() / 16., voxel.y() / 16., voxel.z() / 16.);
        float tone = .76f + (voxel.x() + 2 * voxel.y() + voxel.z() + 4) * .018f;
        cube(
            p,
            buffers,
            ROCK[i],
            1f / 32,
            alpha,
            tone,
            tone,
            tone,
            PlanetoidModel.hiddenFaces(voxels, voxel),
            voxel);
        p.popPose();
      }
      p.popPose();
    }
  }

  private static void cube(
      PoseStack p,
      MultiBufferSource buffers,
      ResourceLocation texture,
      float h,
      float alpha,
      float red,
      float green,
      float blue) {
    cube(p, buffers, texture, h, alpha, red, green, blue, 0, null);
  }

  private static void cube(
      PoseStack p,
      MultiBufferSource buffers,
      ResourceLocation texture,
      float h,
      float alpha,
      float red,
      float green,
      float blue,
      int hidden,
      PlanetoidModel.Voxel voxel) {
    var v = buffers.getBuffer(RenderType.entityTranslucent(texture));
    float[][] corners = {
      {-h, -h, -h},
      {h, -h, -h},
      {h, h, -h},
      {-h, h, -h},
      {-h, -h, h},
      {h, -h, h},
      {h, h, h},
      {-h, h, h}
    };
    int[][] faces = {
      {0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}
    };
    float[][] normals = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    for (int f = 0; f < faces.length; f++)
      if ((hidden & (1 << f)) == 0)
        for (int i = 0; i < 4; i++) {
          float shade = f == 4 ? 1 : f == 5 ? .72f : .88f;
          var c = corners[faces[f][i]];
          var n = normals[f];
          float[] uv =
              voxel == null
                  ? new float[] {i == 1 || i == 2 ? 1 : 0, i >= 2 ? 1 : 0}
                  : MeteorSurface.uv(voxel, f, i);
          v.addVertex(p.last(), c[0], c[1], c[2])
              .setColor(red * shade, green * shade, blue * shade, alpha)
              .setUv(uv[0], uv[1])
              .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
              .setLight(15728880)
              .setNormal(p.last(), n[0], n[1], n[2]);
        }
  }

  private OrbitRenderer() {}
}
