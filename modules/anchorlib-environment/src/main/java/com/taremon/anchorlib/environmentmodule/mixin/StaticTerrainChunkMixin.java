package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy;

/** Both normal Level.setBlock and direct chunk writers; before any state, light or BE mutation. */
@Mixin(LevelChunk.class)
public abstract class StaticTerrainChunkMixin {
  @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
  private void taremon$protect(
      BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> ci) {
    var self = (LevelChunk) (Object) this;
    if (ConstructionPolicy.blocked(self.getLevel(), pos)) ci.setReturnValue(null);
  }

  @Inject(method = "setBlockState", at = @At("RETURN"))
  private void taremon$changed(
      BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> ci) {
    if (ci.getReturnValue() == null) return;
    var self = (LevelChunk) (Object) this;
    if (self.getLevel() instanceof net.minecraft.server.level.ServerLevel server)
      com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.changed(server, pos);
    else ConstructionPolicy.clientChanged.accept(self.getLevel(), pos);
  }
}
