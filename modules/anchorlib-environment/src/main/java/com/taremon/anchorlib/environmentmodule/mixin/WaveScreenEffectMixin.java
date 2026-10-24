package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.tags.FluidTags;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class WaveScreenEffectMixin {
  @Inject(method = "renderScreenEffect", at = @At("TAIL"))
  private static void waveOverlay(Minecraft mc, PoseStack pose, CallbackInfo ci) {
    var p = mc.gameRenderer.getMainCamera().getPosition();
    if (mc.player != null
        && !mc.player.isSpectator()
        && !mc.player.isEyeInFluid(FluidTags.WATER)
        && com.taremon.anchorlib.environmentmodule.client.WaveRenderer.submerged(p.x, p.y, p.z))
      ScreenEffectRenderer.renderFluid(
          mc, pose, ResourceLocation.withDefaultNamespace("textures/misc/underwater.png"));
  }
}
