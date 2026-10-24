package com.taremon.anchorlib.environmentmodule.mixin;
import com.mojang.blaze3d.platform.Window;
import com.taremon.anchorlib.environmentmodule.client.RenderResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Window.class)
public abstract class EnvironmentWindowMixin {
  @Inject(method = "close", at = @At("HEAD"))
  private void releaseEnvironmentGraphics(CallbackInfo ci) {
    RenderResources.shutdown();
  }
}
