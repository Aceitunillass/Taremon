package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy;

@Mixin(BucketItem.class)
public abstract class StaticTerrainBucketMixin extends Item {
  @Shadow @Final private Fluid content;

  protected StaticTerrainBucketMixin(Properties p) {
    super(p);
  }

  @Inject(method = "use", at = @At("HEAD"), cancellable = true)
  private void taremon$bucket(
      Level level,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci) {
    var hit =
        getPlayerPOVHitResult(
            level,
            player,
            content == Fluids.EMPTY ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE);
    if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
    var at = hit.getBlockPos();
    var state = level.getBlockState(at);
    boolean contained =
        state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlockContainer
            && content == Fluids.WATER;
    var target = content == Fluids.EMPTY || contained ? at : at.relative(hit.getDirection());
    if (ConstructionPolicy.reject(level, target, player))
      ci.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
  }
}
