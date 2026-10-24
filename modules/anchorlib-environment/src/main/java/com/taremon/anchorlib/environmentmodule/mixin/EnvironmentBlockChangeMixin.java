package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Includes commands, fluids and programmatic state changes with no neighbor notifications. */
@Mixin(ServerLevel.class)
public abstract class EnvironmentBlockChangeMixin {
  @Inject(method = "onBlockStateChange", at = @At("HEAD"))
  private void taremon$environmentChanged(
      BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
    if (oldState != newState)
      com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.changed(
          (ServerLevel) (Object) this, pos);
  }
}
