package com.taremon.shores.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Extend fluid contact only for the mod's biological organisms; vanilla actors and collision remain unchanged. */
@Mixin(Entity.class)
public abstract class BiologicalWaterContactMixin {
  @Inject(method = "isInWater", at = @At("RETURN"), cancellable = true)
  private void taremon$localTidalWater(CallbackInfoReturnable<Boolean> result) {
    if (!result.getReturnValue()
        && com.taremon.shores.biology.EcosystemWater.wet((Entity) (Object) this))
      result.setReturnValue(true);
  }
}
