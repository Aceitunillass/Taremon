package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import com.taremon.shores.entity.PorousBody;

public final class SpongeExpressions {
  private static final net.minecraft.resources.ResourceLocation TEXTURE =
      net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
          "taremon_shores", "textures/entity/sponge_osculum.png");

  public static void pore(
      PorousBody e,
      PoseStack p,
      MultiBufferSource buffers,
      float[] box,
      int index,
      float partial,
      int light) {
    double time = e.visualTicks + partial * e.ecologicalRate(), phase = time * .12 + index * .7;
    boolean feeding = e.visualActivity().equals("FEED");
    float angle =
        feeding
            ? (float) (.35 + .65 * Math.pow(Math.sin(phase), 2))
            : (float) (.10 + .12 * Math.pow(Math.sin(phase * .35), 2));
    var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
    p.pushPose();
    p.translate((box[0] + box[3]) * .5, box[4] + .001, (box[2] + box[5]) * .5);
    for (int side : new int[] {-1, 1}) {
      p.pushPose();
      p.mulPose(com.mojang.math.Axis.ZP.rotation(side * angle));
      float x = side < 0 ? -1 / 16f : 0, X = x + 1 / 16f, z = -1 / 16f, Z = 1 / 16f;
      FlatVisuals.quad(
          p,
          out,
          new float[] {x, 0, z, X, 0, z, X, 0, Z, x, 0, Z},
          0xffffff,
          light,
          1,
          new float[] {
            side < 0 ? 0 : .5f,
            0,
            side < 0 ? .5f : 1,
            0,
            side < 0 ? .5f : 1,
            1,
            side < 0 ? 0 : .5f,
            1
          });
      p.popPose();
    }
    p.popPose();
  }
}
