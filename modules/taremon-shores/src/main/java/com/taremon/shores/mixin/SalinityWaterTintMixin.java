package com.taremon.shores.mixin;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeColors.class)
public abstract class SalinityWaterTintMixin {
  @Inject(method = "getAverageWaterColor", at = @At("RETURN"), cancellable = true)
  private static void shoresSalinity(
      BlockAndTintGetter world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
    cir.setReturnValue(
        com.taremon.shores.client.BiologyClient.waterTint(pos, cir.getReturnValue()));
  }
}
