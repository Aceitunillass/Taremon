package com.taremon.anchorlib.environmentmodule.mixin;

import com.taremon.anchorlib.environmentmodule.client.LocalSkyController;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces camera-local vanilla weather layers visually; the world's weather and lighting stay untouched. */
@Mixin(LevelRenderer.class)
public abstract class LocalWeatherMixin {
  @Redirect(
      method = {"renderSnowAndRain", "tickRain"},
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
  private float fadeGlobalPrecipitation(ClientLevel level, float partialTick) {
    return level.getRainLevel(partialTick)
        * (1 - LocalSkyController.frame(partialTick).climateBlend());
  }

  @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
  private void fadeGlobalClouds(
      PoseStack pose,
      Matrix4f view,
      Matrix4f projection,
      float partialTick,
      double x,
      double y,
      double z,
      CallbackInfo ci) {
    float blend = LocalSkyController.frame(partialTick).climateBlend();
    if (blend >= 1) {
      RenderSystem.setShaderColor(1, 1, 1, 1);
      ci.cancel();
      return;
    }
    RenderSystem.setShaderColor(1, 1, 1, 1 - blend);
  }

  @Inject(method = "renderClouds", at = @At("RETURN"))
  private void restoreCloudColor(
      PoseStack pose,
      Matrix4f view,
      Matrix4f projection,
      float partialTick,
      double x,
      double y,
      double z,
      CallbackInfo ci) {
    RenderSystem.setShaderColor(1, 1, 1, 1);
  }
}
