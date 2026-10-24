package com.taremon.shores.client;

import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.shores.ecology.ShoreMorph;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

public final class ReproductiveEffects {
  private static final ResourceLocation WHITE =
      ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

  public static void emission(
      double time,
      String morph,
      float partial,
      PoseStack pose,
      MultiBufferSource buffers,
      int light) {
    if (time < 0 || time >= 160) return;
    var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
    float alpha = (float) (.88 * Math.min(1, (160 - time) / 24));
    for (var sheet :
        com.taremon.shores.biology.ReproductionVisual.emissionSheets(
            time, com.taremon.shores.biology.ReproductionVisual.emissionRadius(morph)))
      FlatVisuals.quad(pose, out, sheet.xyz(), sheet.color(), LightTexture.FULL_BRIGHT, alpha);
  }

  public static void render(
      ArticulatedBody e, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
    if (e.babyVisual()
        || !java.util.Set.of("COURTSHIP", "RECEPTIVE", "INSEMINATED").contains(e.state())) return;
    float radius = com.taremon.shores.biology.ReproductionVisual.emissionRadius(e.morph().name());
    var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
    double time = e.visualTime + partial * e.simulationSpeed();
    for (var sheet : com.taremon.shores.biology.ReproductionVisual.emissionSheets(time, radius))
      FlatVisuals.quad(pose, out, sheet.xyz(), sheet.color(), light, .88f);
  }
}
