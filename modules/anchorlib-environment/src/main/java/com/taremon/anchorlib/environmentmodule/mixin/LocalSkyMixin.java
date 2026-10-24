package com.taremon.anchorlib.environmentmodule.mixin;

import com.mojang.blaze3d.vertex.VertexBuffer;
import com.taremon.anchorlib.environmentmodule.client.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LocalSkyMixin {
  @Shadow private VertexBuffer skyBuffer;
  @Shadow private VertexBuffer starBuffer;
  @Shadow private VertexBuffer darkBuffer;

  @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
  private void localSunSky(
      Matrix4f view,
      Matrix4f projection,
      float partialTick,
      Camera camera,
      boolean blocked,
      Runnable fog,
      CallbackInfo ci) {
    if (blocked
        || camera.getFluidInCamera() == FogType.LAVA
        || camera.getFluidInCamera() == FogType.POWDER_SNOW) return;
    if (camera.getEntity() instanceof LivingEntity e
        && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return;
    var frame = LocalSkyController.frame(partialTick);
    if (frame.blend() <= 0) return;
    LocalSkyRenderer.render(
        view, projection, partialTick, fog, skyBuffer, starBuffer, darkBuffer, frame);
    ci.cancel();
  }
}
