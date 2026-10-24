package com.taremon.shores.reef;

import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.BiologySpawnItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;

/** Manual placement permits any medium; a suitable clicked reef still settles immediately. */
public final class ReefSpawnItem extends SafeFaunaSpawnEgg {
  public ReefSpawnItem(
      java.util.function.Supplier<? extends EntityType<? extends MetabolicBody>> type,
      Item.Properties p) {
    super(type, 0xA59079, 0x63BCBB, p);
  }

  @Override
  public InteractionResult useOn(UseOnContext c) {
    if (c.getLevel() instanceof ServerLevel l) {
      var at = c.getClickedPos().relative(c.getClickedFace());
      var a = BiologySpawnItem.anchor(l, at);
      if (a != null) {
        var e =
            (ReefEchinodermEntity)
                com.taremon.shores.ShoreContent.FAUNA
                    .get(FaunaMorph.REEF_ECHINODERM)
                    .get()
                    .create(l);
        if (e != null) {
          e.ecosystemId = a.id;
          e.setPos(net.minecraft.world.phys.Vec3.atCenterOf(at));
          if (e.settle(l, c.getClickedPos(), c.getClickedFace())
              && com.taremon.shores.biology.ManualSpawnPlacement.clear(l, e)
              && l.addFreshEntity(e)) {
            a.participants.register(e);
            if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild)
              c.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
          }
          a.participants.remove(e.getUUID());
        }
      }
    }
    return super.useOn(c);
  }
}
