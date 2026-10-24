package com.taremon.shores.reef;

import com.taremon.shores.biology.BiologySpawnItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;

public final class SymbiontSpawnItem extends Item {
  public SymbiontSpawnItem(Properties p) {
    super(p);
  }

  public InteractionResult useOn(UseOnContext c) {
    if (!(c.getLevel() instanceof ServerLevel l)) return InteractionResult.SUCCESS;
    var pos = c.getClickedPos().relative(c.getClickedFace());
    var a = BiologySpawnItem.anchor(l, pos);
    if (a == null || !l.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER))
      return InteractionResult.FAIL;
    var e = com.taremon.shores.ShoreContent.REEF_SYMBIONT.get().create(l);
    if (e == null) return InteractionResult.FAIL;
    e.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos));
    e.initialize(a, .12);
    if (!l.addFreshEntity(e)) {
      a.participants.remove(e.getUUID());
      return InteractionResult.FAIL;
    }
    if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild)
      c.getItemInHand().shrink(1);
    return InteractionResult.CONSUME;
  }
}
