package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guard before destroyBlock creates loot/sounds, not just before its final chunk write. */
@Mixin(Level.class)
public abstract class StaticTerrainLevelMixin {
  @Inject(
      method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
      at = @At("HEAD"),
      cancellable = true)
  private void taremon$destroy(
      BlockPos p, boolean drops, Entity actor, int limit, CallbackInfoReturnable<Boolean> ci) {
    if (com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.blocked(
        (Level) (Object) this, p)) ci.setReturnValue(false);
  }
}
