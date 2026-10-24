package com.taremon.anchorlib.environmentmodule.mixin;

import com.taremon.anchorlib.environmentmodule.client.LocalSkyController;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class LocalCloudColorMixin {
  @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
  private void localCloudColor(float partialTick, CallbackInfoReturnable<Vec3> ci) {
    var frame = LocalSkyController.frame(partialTick);
    if (frame.blend() > 0) ci.setReturnValue(frame.clouds(ci.getReturnValue()));
  }
}
