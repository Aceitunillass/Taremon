package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class WaveCameraMixin {
  @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
  private void waveWater(CallbackInfoReturnable<FogType> ci) {
    var p = ((Camera) (Object) this).getPosition();
    if (ci.getReturnValue() == FogType.NONE
        && com.taremon.anchorlib.environmentmodule.client.WaveRenderer.submerged(p.x, p.y, p.z))
      ci.setReturnValue(FogType.WATER);
  }
}
