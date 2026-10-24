package com.taremon.shores.fauna;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.reproduction.BirthBudget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

public final class FaunaBirth {
  public static boolean spawn(
      ServerLevel l,
      EcosystemData.Anchor a,
      BroodRecord brood,
      BroodRecord.Birth b,
      double x,
      double y,
      double z) {
    if (!BirthBudget.acquire(l, a.id)) return false;
    if (l.getEntity(b.id()) != null) {
      brood.consume(b);
      return true;
    }
    var c = ShoreContent.FAUNA.get((FaunaMorph) b.morph()).get().create(l);
    if (c == null) return false;
    c.setUUID(b.id());
    c.ecosystemId = a.id;
    c.born(b.genome(), brood.mother, brood.father, b.mass());
    c.refreshDimensions();
    boolean expanded = c.morph().pelagicForaging();
    boolean placed = false;
    for (int i = 0; i < 12; i++) {
      double angle = (i + b.index() * 3) * Math.PI / 4,
          r = (expanded ? Math.max(.5, c.getBbWidth() * 1.75) : .5) + i / 8.;
      double px = x + Math.cos(angle) * r, pz = z + Math.sin(angle) * r;
      if (!a.contains(px, y, pz) || !l.hasChunkAt(BlockPos.containing(px, y, pz))) continue;
      c.setPos(px, y, pz);
      boolean granular = c instanceof ForagingBody e && e.prepareBuriedBirth();
      if ((granular || l.noCollision(c, c.getBoundingBox()))
          && (!expanded
              || !l.getEntities(
                          c,
                          c.getBoundingBox().inflate(.03),
                          e ->
                              e instanceof MetabolicBody
                                  || e instanceof com.taremon.shores.entity.ArticulatedBody
                                  || e instanceof com.taremon.shores.entity.ModularBody)
                      .iterator()
                      .hasNext()
                  && (granular
                      || l.getFluidState(c.blockPosition())
                          .is(net.minecraft.tags.FluidTags.WATER)))) {
        placed = true;
        break;
      }
    }
    if (!placed) return false;
    brood.consume(b);
    if (!b.viable() || !l.addFreshEntity(c)) {
      a.biology
          .cell(a.grid(l.dimension().location().toString()).cellAt(x, y, z))
          .add(CellResources.Resource.DETRITUS, b.mass());
      return true;
    }
    a.participants.register(c);
    if (c instanceof com.taremon.shores.reef.ReefEchinodermEntity reef
        && brood.mother != null
        && l.getEntity(brood.mother)
            instanceof com.taremon.shores.reef.ReefEchinodermEntity parent) {
      var sym = parent.symbiont();
      if (sym != null) sym.split(l, a, Math.min(.025, sym.state.mass * .1), reef);
    }
    com.taremon.shores.inspection.ShoreObservations.observe(l, a, c);
    EcosystemData.get(l).setDirty();
    return true;
  }

  private FaunaBirth() {}
}
