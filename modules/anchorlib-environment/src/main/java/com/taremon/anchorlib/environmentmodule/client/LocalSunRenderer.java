package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Small translucent fullbright world-aligned cube. Local phase palette, texel glitter and bob; no spherical halo. */
public final class LocalSunRenderer implements BlockEntityRenderer<LocalSunBlockEntity> {
  private static RenderType layer(ResourceLocation texture) {
    return RenderType.create(
        "local_sun_surface",
        DefaultVertexFormat.POSITION_TEX_COLOR,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        true,
        RenderType.CompositeState.builder()
            .setShaderState(
                new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
            .createCompositeState(false));
  }

  private static RenderType flareLayer;
  private static RenderType coreLayer;

  private static RenderType coreLayer() {
    if (coreLayer == null) {
      var image = new NativeImage(256, 8, false);
      for (int frame = 0; frame < 32; frame++)
        for (int y = 0; y < 8; y++)
          for (int x = 0; x < 8; x++) {
            int v = SunSurface.grayscale(x, y, frame);
            image.setPixelRGBA(frame * 8 + x, y, 0xff000000 | v << 16 | v << 8 | v);
          }
      var texture = new DynamicTexture(image);
      var location =
          Minecraft.getInstance().getTextureManager().register("local_sun_surface", texture);
      coreLayer = layer(location);
      var glow = new NativeImage(256, 8, false);
      for (int f = 0; f < 32; f++)
        for (int y = 0; y < 8; y++)
          for (int x = 0; x < 8; x++) {
            int v = SunSurface.flare(x, y, f);
            glow.setPixelRGBA(f * 8 + x, y, 0xff000000 | v << 16 | v << 8 | v);
          }
      var gloc =
          Minecraft.getInstance()
              .getTextureManager()
              .register("local_sun_plasma", new DynamicTexture(glow));
      flareLayer =
          RenderType.create(
              "local_sun_plasma",
              DefaultVertexFormat.POSITION_TEX_COLOR,
              VertexFormat.Mode.QUADS,
              1536,
              false,
              false,
              RenderType.CompositeState.builder()
                  .setShaderState(
                      new RenderStateShard.ShaderStateShard(
                          GameRenderer::getPositionTexColorShader))
                  .setTextureState(new RenderStateShard.TextureStateShard(gloc, false, false))
                  .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                  .setCullState(RenderStateShard.NO_CULL)
                  .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                  .createCompositeState(false));
    }
    return coreLayer;
  }

  public LocalSunRenderer(BlockEntityRendererProvider.Context context) {}

  @Override
  public void render(
      LocalSunBlockEntity sun,
      float partialTick,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      int overlay) {
    if (sun.getLevel() == null
        || !AtmosphereVisibility.visible(Minecraft.getInstance().gameRenderer.getMainCamera()))
      return;
    var profile = sun.profile();
    if (profile == null) return;
    var climate = LocalSkyController.climateFor(profile);
    double progress =
        climate == null
            ? profile.phase(sun.getLevel().getGameTime(), partialTick)
            : (climate.angle(LocalSkyController.elapsed(partialTick)) + .5) % 1;
    var color = SolarClimate.appearance(progress);
    // Clouds occlude by their world depth; global weather must not erase the source.
    double visibility = 1;
    OrbitRenderer.render(sun, partialTick, pose, buffers);
    pose.pushPose();
    pose.translate(.5, .5, .5);
    double time =
        climate == null
            ? sun.getLevel().getGameTime() + partialTick
            : climate.time(LocalSkyController.elapsed(partialTick));
    pose.translate(0, LocalSunVisual.bob(time), 0);
    double peak = Math.max(color.r(), Math.max(color.g(), color.b()));
    float red = (float) Math.max(.18, color.r() / peak),
        green = (float) Math.max(.18, color.g() / peak),
        blue = (float) Math.max(.18, color.b() / peak);
    float brightness = (float) LocalSunVisual.surface(color.intensity());
    core(
        pose,
        buffers.getBuffer(coreLayer()),
        SunSurface.frame(time),
        red * brightness,
        green * brightness,
        blue * brightness,
        (float) LocalSunVisual.opacity(color.intensity(), visibility));
    float glow = (float) (.08 + .15 * color.intensity()) * (float) visibility;
    core(
        pose,
        buffers.getBuffer(flareLayer),
        SunSurface.frame(time),
        (red * .45f + .55f) * glow,
        (green * .45f + .55f) * glow,
        (blue * .45f + .55f) * glow,
        1);
    pose.popPose();
  }

  private static void core(
      PoseStack pose, VertexConsumer v, int frame, float r, float g, float b, float alpha) {
    var m = pose.last();
    int face = 0;
    for (var xyz : LocalSunCube.FACES) {
      int f = (frame + face * 3) % 32;
      float left = f / 32f, right = (f + 1) / 32f;
      float shade = face == 4 ? 1 : face == 5 ? .78f : face < 2 ? .96f : .88f;
      float[][] uv = {{left, 1}, {left, 0}, {right, 0}, {right, 1}};
      for (int i = 0; i < 4; i++)
        v.addVertex(m, xyz[i * 3] / 16, xyz[i * 3 + 1] / 16, xyz[i * 3 + 2] / 16)
            .setColor(r * shade, g * shade, b * shade, alpha)
            .setUv(uv[i][0], uv[i][1]);
      face++;
    }
  }

  @Override
  public net.minecraft.world.phys.AABB getRenderBoundingBox(LocalSunBlockEntity sun) {
    return new net.minecraft.world.phys.AABB(sun.getBlockPos()).inflate(1.5);
  }

  @Override
  public int getViewDistance() {
    return 256;
  }
}
