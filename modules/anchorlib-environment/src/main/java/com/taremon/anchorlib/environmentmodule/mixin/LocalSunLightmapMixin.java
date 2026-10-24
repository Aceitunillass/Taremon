package com.taremon.anchorlib.environmentmodule.mixin;

import com.taremon.anchorlib.environmentmodule.client.LocalSkyController;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
public abstract class LocalSunLightmapMixin {
  @Shadow private boolean updateLightTexture;
  @Unique private boolean shores$wasLocal;
  @Unique private float shores$ambient = Float.NaN, shores$worldDarken = Float.NaN;

  @Unique
  private java.lang.ref.WeakReference<ClientLevel> shores$level =
      new java.lang.ref.WeakReference<>(null);

  @Unique private double shores$gamma = Double.NaN, shores$darkness = Double.NaN;

  @Inject(method = "updateLightTexture", at = @At("HEAD"))
  private void localVisualRefresh(float partialTick, CallbackInfo ci) {
    var mc = net.minecraft.client.Minecraft.getInstance();
    if (mc.level == null) {
      shores$level.clear();
      return;
    }
    // Vanilla calls getSkyDarken with 1.0, not the render partial. Preserve that exact sampling
    // time.
    var frame = LocalSkyController.frame(1);
    boolean active = frame.blend() > 0;
    float ambient =
        frame.ambient(
            mc.level.getSkyDarken(1), mc.level.getRainLevel(1), mc.level.getThunderLevel(1));
    double gamma = mc.options.gamma().get(), darkness = mc.options.darknessEffectScale().get();
    float worldDarken = mc.gameRenderer.getDarkenWorldAmount(partialTick);
    boolean interpolated =
        mc.player != null
            && (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS)
                || mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)
                || mc.gameRenderer.getDarkenWorldAmount(partialTick) > 0);
    if (mc.level != shores$level.get()
        || active != shores$wasLocal
        || active
            && (Float.floatToIntBits(ambient) != Float.floatToIntBits(shores$ambient)
                || gamma != shores$gamma
                || darkness != shores$darkness
                || Float.floatToIntBits(worldDarken) != Float.floatToIntBits(shores$worldDarken)
                || interpolated)) updateLightTexture = true;
    // Never clear a vanilla/other-mod dirty request. Torch flicker and all tick changes still
    // refresh normally.
    shores$wasLocal = active;
    shores$ambient = ambient;
    shores$gamma = gamma;
    shores$darkness = darkness;
    shores$worldDarken = worldDarken;
    if (shores$level.get() != mc.level) shores$level = new java.lang.ref.WeakReference<>(mc.level);
  }

  @Redirect(
      method = "updateLightTexture",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"))
  private float localVisualSkylight(ClientLevel level, float partialTick) {
    var frame = LocalSkyController.frame(partialTick);
    return frame.ambient(
        level.getSkyDarken(partialTick),
        level.getRainLevel(partialTick),
        level.getThunderLevel(partialTick));
  }
}
