package com.taremon.anchorlib.environmentmodule.mixin;

import com.taremon.anchorlib.environmentmodule.client.LocalSkyController;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(FogRenderer.class)
public abstract class LocalSunFogMixin {
  @Redirect(
      method = "setupColor",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;"))
  private static Vec3 localHorizonSky(ClientLevel level, Vec3 pos, float partialTick) {
    return LocalSkyController.frame(partialTick).sky(level.getSkyColor(pos, partialTick));
  }

  @Redirect(
      method = "lambda$setupColor$0",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getBrightnessDependentFogColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;"))
  private static Vec3 localHorizonBrightness(
      DimensionSpecialEffects effects, Vec3 biomeColor, float daylight) {
    var mc = net.minecraft.client.Minecraft.getInstance();
    float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
    return effects.getBrightnessDependentFogColor(
        biomeColor, LocalSkyController.frame(partial).daylight(daylight));
  }

  @Redirect(
      method = "setupColor",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getSunriseColor(FF)[F"))
  private static float[] fadeVanillaSunrise(
      DimensionSpecialEffects effects, float angle, float partialTick) {
    float[] color = effects.getSunriseColor(angle, partialTick);
    if (color == null) return null;
    var frame = LocalSkyController.frame(partialTick);
    if (frame.blend() == 0) return color;
    var copy = color.clone();
    copy[3] *= (float) (1 - frame.blend());
    return copy;
  }

  @Redirect(
      method = "setupColor",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
  private static float localRain(ClientLevel level, float partialTick) {
    return LocalSkyController.frame(partialTick).rain(level.getRainLevel(partialTick));
  }

  @Redirect(
      method = "setupColor",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
  private static float localThunder(ClientLevel level, float partialTick) {
    return LocalSkyController.frame(partialTick).thunder(level.getThunderLevel(partialTick));
  }
}
