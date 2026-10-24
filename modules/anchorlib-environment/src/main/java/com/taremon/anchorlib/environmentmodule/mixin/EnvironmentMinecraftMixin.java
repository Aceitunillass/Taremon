package com.taremon.anchorlib.environmentmodule.mixin;
import net.minecraft.client.Minecraft;
import com.taremon.anchorlib.environmentmodule.client.RenderResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public abstract class EnvironmentMinecraftMixin {
  @Inject(method = "close", at = @At("HEAD"))
  private void releaseEnvironmentGraphics(CallbackInfo ci) {
    RenderResources.releaseAll();
    RenderResources.drain();
  }
}
