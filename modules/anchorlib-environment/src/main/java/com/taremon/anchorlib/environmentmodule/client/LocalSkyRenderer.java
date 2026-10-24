package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.taremon.anchorlib.environmentmodule.sky.LocalSkyProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Reuses vanilla sky/star VBOs; blends celestial layers rather than interpolating wrapped angles. */
public final class LocalSkyRenderer {
  public static final ResourceLocation SUN =
      ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
  private static final ResourceLocation MOON =
      ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");

  public static void render(
      Matrix4f view,
      Matrix4f projection,
      float partialTick,
      Runnable fog,
      VertexBuffer sky,
      VertexBuffer stars,
      VertexBuffer dark,
      LocalSkyController.Frame frame) {
    var mc = Minecraft.getInstance();
    if (!AtmosphereVisibility.visible(mc.gameRenderer.getMainCamera())) return;
    var level = mc.level;
    var pose = new PoseStack();
    pose.mulPose(view);
    fog.run();
    RenderSystem.depthMask(false);
    RenderSystem.disableCull();
    try {
      var color =
          frame.sky(level.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(), partialTick));
      RenderSystem.setShader(GameRenderer::getPositionShader);
      RenderSystem.setShaderColor((float) color.x, (float) color.y, (float) color.z, 1);
      sky.bind();
      sky.drawWithShader(pose.last().pose(), projection, GameRenderer.getPositionShader());
      VertexBuffer.unbind();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      sunrise(
          pose,
          level.getTimeOfDay(partialTick),
          level.effects().getSunriseColor(level.getTimeOfDay(partialTick), partialTick),
          (float) (1 - frame.blend()));
      for (var s : frame.suns()) {
        sunrise(
            pose,
            (float) s.angle(),
            level.effects().getSunriseColor((float) s.angle(), partialTick),
            (float) s.weight() * .30f);
        SunCentricSky.render(view, projection, s);
      }
      RenderSystem.blendFuncSeparate(
          GlStateManager.SourceFactor.SRC_ALPHA,
          GlStateManager.DestFactor.ONE,
          GlStateManager.SourceFactor.ONE,
          GlStateManager.DestFactor.ZERO);
      float weather = 1 - level.getRainLevel(partialTick);
      celestial(
          pose,
          projection,
          stars,
          fog,
          level.getTimeOfDay(partialTick),
          (float) (1 - frame.blend()),
          weather,
          level.getStarBrightness(partialTick),
          false,
          level.getMoonPhase());
      for (var s : frame.suns())
        celestial(
            pose,
            projection,
            stars,
            fog,
            (float) s.angle(),
            (float) s.weight(),
            s.climate() == null ? weather : 1 - (float) s.climate().rain(s.elapsed()) * .8f,
            (float) LocalSkyProfile.stars(s.angle()),
            true,
            0);
      RenderSystem.disableBlend();
      RenderSystem.setShader(GameRenderer::getPositionShader);
      var horizon = frame.sky(net.minecraft.world.phys.Vec3.ZERO);
      RenderSystem.setShaderColor((float) horizon.x, (float) horizon.y, (float) horizon.z, 1);
      if (mc.player.getEyePosition(partialTick).y < level.getLevelData().getHorizonHeight(level)) {
        pose.pushPose();
        pose.translate(0, 12, 0);
        dark.bind();
        dark.drawWithShader(pose.last().pose(), projection, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
        pose.popPose();
      }
    } finally {
      VertexBuffer.unbind();
      RenderSystem.setShaderColor(1, 1, 1, 1);
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableBlend();
      RenderSystem.enableCull();
      RenderSystem.depthMask(true);
      fog.run();
    }
  }

  private static void celestial(
      PoseStack pose,
      Matrix4f projection,
      VertexBuffer stars,
      Runnable fog,
      float angle,
      float weight,
      float weather,
      float brightness,
      boolean local,
      int moonPhase) {
    if (weight <= 0) return;
    pose.pushPose();
    pose.mulPose(Axis.YP.rotationDegrees(-90));
    pose.mulPose(Axis.XP.rotationDegrees(angle * 360));
    var matrix = pose.last().pose();
    RenderSystem.setShader(GameRenderer::getPositionTexShader);
    // Local celestial body is the world-anchored Local Sun block, not a second skybox pair.
    if (!local) {
      RenderSystem.setShaderTexture(0, SUN);
      RenderSystem.setShaderColor(1, 1, 1, weight * weather);
      quad(matrix, 30, 100, 0, 0, 1, 1);
      RenderSystem.setShaderTexture(0, MOON);
      RenderSystem.setShaderColor(1, 1, 1, weight * weather);
      int x = moonPhase % 4, y = moonPhase / 4 % 2;
      quad(matrix, 20, -100, x / 4f, y / 2f, (x + 1) / 4f, (y + 1) / 2f);
    }
    brightness *= weather;
    if (brightness > 0) {
      RenderSystem.setShaderColor(brightness, brightness, brightness, brightness * weight);
      FogRenderer.setupNoFog();
      stars.bind();
      stars.drawWithShader(matrix, projection, GameRenderer.getPositionShader());
      VertexBuffer.unbind();
      fog.run();
    }
    pose.popPose();
  }

  public static void quad(
      Matrix4f matrix, float size, float y, float u0, float v0, float u1, float v1) {
    var b =
        Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
    b.addVertex(matrix, -size, y, -size).setUv(u0, v0);
    b.addVertex(matrix, size, y, -size).setUv(u1, v0);
    b.addVertex(matrix, size, y, size).setUv(u1, v1);
    b.addVertex(matrix, -size, y, size).setUv(u0, v1);
    BufferUploader.drawWithShader(b.buildOrThrow());
  }

  private static void sunrise(PoseStack pose, float angle, float[] color, float weight) {
    if (color == null || weight <= 0) return;
    RenderSystem.setShader(GameRenderer::getPositionColorShader);
    RenderSystem.setShaderColor(1, 1, 1, 1);
    pose.pushPose();
    pose.mulPose(Axis.XP.rotationDegrees(90));
    pose.mulPose(Axis.ZP.rotationDegrees(Math.sin(angle * Math.PI * 2) < 0 ? 180 : 0));
    pose.mulPose(Axis.ZP.rotationDegrees(90));
    var m = pose.last().pose();
    var b =
        Tesselator.getInstance()
            .begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
    b.addVertex(m, 0, 100, 0).setColor(color[0], color[1], color[2], color[3] * weight);
    for (int i = 0; i <= 16; i++) {
      double a = i * Math.PI / 8;
      float s = (float) Math.sin(a), c = (float) Math.cos(a);
      b.addVertex(m, s * 120, c * 120, -c * 40 * color[3])
          .setColor(color[0], color[1], color[2], 0);
    }
    BufferUploader.drawWithShader(b.buildOrThrow());
    pose.popPose();
  }
}
