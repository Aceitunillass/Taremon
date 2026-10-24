package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Keep vanilla side walls and bottom; only the upper cap belongs to the animated renderer. */
@Mixin(LiquidBlockRenderer.class)
public abstract class WaveFluidSurfaceMixin {
  @ModifyVariable(method = "tesselate", at = @At("HEAD"), argsOnly = true)
  private VertexConsumer waveSurface(
      VertexConsumer original,
      BlockAndTintGetter world,
      BlockPos pos,
      VertexConsumer unused,
      BlockState state,
      FluidState fluid) {
    if (!fluid.is(net.minecraft.tags.FluidTags.WATER)
        || !com.taremon.anchorlib.environmentmodule.client.WaveRenderer.replacesTop(pos))
      return original;
    return com.taremon.anchorlib.environmentmodule.client.WaveFluidVertices.wrap(
        original, pos.getY(), 0);
  }

  @Inject(method = "tesselate", at = @At("RETURN"))
  private void waveFinished(
      BlockAndTintGetter world,
      BlockPos pos,
      VertexConsumer out,
      BlockState state,
      FluidState fluid,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
    com.taremon.anchorlib.environmentmodule.client.WaveFluidVertices.finish();
  }
}
