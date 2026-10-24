package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.*;
import com.google.gson.*;
import java.util.*;

/** Quarter-texture patches follow the host render transform; no per-frond Entity or enlarged texels. */
public final class SkinAlgaeRenderer {
  private record Cached(String json, JsonArray patches) {}

  private static final Map<Entity, Cached> cache = new WeakHashMap<>();

  public static void render(
      Entity e,
      ColonialHost host,
      float yaw,
      float partial,
      PoseStack p,
      MultiBufferSource buffers,
      int light) {
    yaw = net.minecraft.util.Mth.rotLerp(partial, e.yRotO, e.getYRot());
    var json = host.algaeVisual();
    if (json.equals("[]")) return;
    var old = cache.get(e);
    if (old == null || !old.json.equals(json)) {
      old = new Cached(json, JsonParser.parseString(json).getAsJsonArray());
      cache.put(e, old);
    }
    var sprite =
        Minecraft.getInstance()
            .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
            .apply(ResourceLocation.withDefaultNamespace("block/seagrass"));
    var out = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
    p.pushPose();
    p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
    for (var raw : old.patches) {
      var n = raw.getAsJsonArray();
      var socket = host.socket(n.get(0).getAsString());
      if (socket == null) continue;
      var at = host.colonyLocalPoint(socket);
      long seed = n.get(1).getAsLong();
      float condition = n.get(3).getAsFloat();
      int color = BiologyVisuals.vegetation(condition);
      int count = Math.max(1, Math.min(4, (int) Math.ceil(n.get(2).getAsDouble() * 2)));
      for (int i = 0; i < count; i++) {
        p.pushPose();
        p.translate(at.x, at.y, at.z);
        p.mulPose(
            new org.joml.Quaternionf()
                .rotationTo(
                    0,
                    1,
                    0,
                    (float) socket.normal().x,
                    (float) socket.normal().y,
                    (float) socket.normal().z));
        p.mulPose(com.mojang.math.Axis.YP.rotationDegrees((seed % 4) * 90 + i * 41));
        float bend =
            (float)
                    Math.sin(
                        (e instanceof com.taremon.shores.fauna.MetabolicBody f
                                    ? f.presentationTime(
                                        Minecraft.getInstance().isPaused() ? 0 : partial)
                                    : e instanceof com.taremon.shores.entity.CarcassEntity c
                                        ? c.presentationTime(
                                            Minecraft.getInstance().isPaused() ? 0 : partial)
                                        : e.tickCount + partial)
                                * .04
                            + seed % 31)
                * .025f;
        float u0 = sprite.getU((i & 1) * .5f),
            u1 = sprite.getU((i & 1) * .5f + .5f),
            v0 = sprite.getV((i >> 1) * .5f),
            v1 = sprite.getV((i >> 1) * .5f + .5f);
        FlatVisuals.quad(
            p,
            out,
            new float[] {-.25f, 0, 0, .25f, 0, 0, .25f + bend, .5f, 0, -.25f + bend, .5f, 0},
            color,
            light,
            1,
            new float[] {u0, v1, u1, v1, u1, v0, u0, v0});
        p.popPose();
      }
    }
    p.popPose();
  }

  private SkinAlgaeRenderer() {}
}
