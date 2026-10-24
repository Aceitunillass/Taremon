package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Use one visual adaptation for both fog color and range. Physical player water tests are untouched. */
@Mixin(FogRenderer.class)
public abstract class WaveFogVisionMixin {
  @Redirect(
      method = {"setupColor", "setupFog"},
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/player/LocalPlayer;getWaterVision()F"))
  private static float waveVision(LocalPlayer player) {
    return com.taremon.anchorlib.environmentmodule.client.SimulationVisuals.waterVision(
        player.getWaterVision());
  }
}
