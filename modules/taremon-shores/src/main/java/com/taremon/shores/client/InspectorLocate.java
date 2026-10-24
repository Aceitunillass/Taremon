package com.taremon.shores.client;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Timed position marker. No teleport, terrain reads or forced chunks. */
public final class InspectorLocate {
  private static Vec3 point;
  private static long expires;

  public static void receive(JsonObject packet) {
    var o = packet.getAsJsonArray("locate");
    var mc = Minecraft.getInstance();
    point = new Vec3(o.get(0).getAsDouble(), o.get(1).getAsDouble(), o.get(2).getAsDouble());
    expires = mc.level == null ? 0 : mc.level.getGameTime() + 200;
    mc.setScreen(null);
  }

  public static void clear() {
    point = null;
  }

  public static void render(RenderLevelStageEvent e) {
    var mc = Minecraft.getInstance();
    if (point == null || mc.level == null || mc.level.getGameTime() > expires) {
      point = null;
      return;
    }
    var p = e.getPoseStack();
    p.pushPose();
    var camera = e.getCamera().getPosition();
    p.translate(-camera.x, -camera.y, -camera.z);
    var buffers = mc.renderBuffers().bufferSource();
    LevelRenderer.renderLineBox(
        p,
        buffers.getBuffer(RenderType.lines()),
        new AABB(point.x - .45, point.y, point.z - .45, point.x + .45, point.y + 1, point.z + .45),
        .95f,
        .85f,
        .3f,
        1);
    p.popPose();
    buffers.endBatch(RenderType.lines());
  }

  private InspectorLocate() {}
}
