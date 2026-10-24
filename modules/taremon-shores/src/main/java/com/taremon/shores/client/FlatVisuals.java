package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** One two-sided no-cull face, zero depth. No coincident reverse face. */
public final class FlatVisuals {
  public static void quad(
      PoseStack pose, VertexConsumer out, float[] xyz, int rgb, int light, float alpha) {
    quad(pose, out, xyz, rgb, light, alpha, new float[] {0, 0, 1, 0, 1, 1, 0, 1});
  }

  public static void quad(
      PoseStack pose,
      VertexConsumer out,
      float[] xyz,
      int rgb,
      int light,
      float alpha,
      float[] uv) {
    float ax = xyz[3] - xyz[0],
        ay = xyz[4] - xyz[1],
        az = xyz[5] - xyz[2],
        bx = xyz[6] - xyz[0],
        by = xyz[7] - xyz[1],
        bz = xyz[8] - xyz[2];
    float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
    float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
    if (len == 0) return;
    nx /= len;
    ny /= len;
    nz /= len;
    for (int k = 0; k < 4; k++)
      out.addVertex(pose.last(), xyz[k * 3], xyz[k * 3 + 1], xyz[k * 3 + 2])
          .setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha)
          .setUv(uv[k * 2], uv[k * 2 + 1])
          .setOverlay(OverlayTexture.NO_OVERLAY)
          .setLight(light)
          .setNormal(pose.last(), nx, ny, nz);
  }
}
