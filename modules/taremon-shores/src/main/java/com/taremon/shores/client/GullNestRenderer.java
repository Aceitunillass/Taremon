package com.taremon.shores.client;

import com.taremon.shores.entity.GullNestEntity;
import com.taremon.shores.biology.GullGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class GullNestRenderer extends EntityRenderer<GullNestEntity> {
  private static final ResourceLocation
      TEXTURE =
          ResourceLocation.fromNamespaceAndPath(
              "taremon_shores", "textures/entity/gull_nest_straw.png"),
      WHITE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

  public GullNestRenderer(EntityRendererProvider.Context c) {
    super(c);
  }

  public ResourceLocation getTextureLocation(GullNestEntity e) {
    return TEXTURE;
  }

  private static final java.util.List<GullGeometry.Surface> CUSHION = GullGeometry.cushion();

  public void render(
      GullNestEntity e, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    var out = b.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
    for (var q : CUSHION) FlatVisuals.quad(p, out, q.xyz(), 0xFFFFFF, light, 1, q.uv());
    var eggOut = b.getBuffer(RenderType.entityCutoutNoCull(WHITE));
    for (var v : GullGeometry.nest(e.eggs()))
      BabyFaunaRenderer.cube(p, eggOut, v.x() / 16f, v.y() / 16f, v.z() / 16f, v.rgb(), light);
    super.render(e, yaw, partial, p, b, light);
  }
}
