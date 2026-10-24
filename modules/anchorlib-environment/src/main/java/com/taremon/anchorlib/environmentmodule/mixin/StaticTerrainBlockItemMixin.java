package com.taremon.anchorlib.environmentmodule.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy;

@Mixin(BlockItem.class)
public abstract class StaticTerrainBlockItemMixin {
  @Inject(method = "place", at = @At("HEAD"), cancellable = true)
  private void taremon$place(BlockPlaceContext c, CallbackInfoReturnable<InteractionResult> ci) {
    var p = c.getClickedPos();
    var item = (BlockItem) (Object) this;
    boolean stop = ConstructionPolicy.reject(c.getLevel(), p, c.getPlayer());
    if (item.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock
        || item.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
      stop |= ConstructionPolicy.reject(c.getLevel(), p.above(), c.getPlayer());
    if (item.getBlock() instanceof net.minecraft.world.level.block.BedBlock)
      stop |=
          ConstructionPolicy.reject(
              c.getLevel(), p.relative(c.getHorizontalDirection()), c.getPlayer());
    if (stop) ci.setReturnValue(InteractionResult.FAIL);
  }
}
