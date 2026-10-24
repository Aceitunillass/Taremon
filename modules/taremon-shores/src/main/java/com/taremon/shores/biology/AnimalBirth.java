package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.reproduction.BirthBudget;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class AnimalBirth {
  private AnimalBirth() {}

  public static boolean spawn(
      ServerLevel level,
      EcosystemData.Anchor a,
      BroodRecord brood,
      BroodRecord.Birth birth,
      double x,
      double y,
      double z) {
    if (birth.morph() instanceof com.taremon.shores.fauna.FaunaMorph)
      return com.taremon.shores.fauna.FaunaBirth.spawn(level, a, brood, birth, x, y, z);
    if (birth.viable() && brood.kind == BroodRecord.Kind.CHONKY && BuriedHatching.granular(level,BlockPos.containing(x,y,z))) {
      var outlet=BuriedHatching.waterOutlet(level,a,BlockPos.containing(x,y,z));
      if(outlet==null)return false;
      x=outlet.getX()+.5;y=outlet.getY()+.1;z=outlet.getZ()+.5;
    }
    if (!BirthBudget.acquire(level, a.id)) return false;
    if (level.getEntity(birth.id()) != null) {
      brood.consume(birth);
      return true;
    }
    if (!birth.viable()) {
      brood.consume(birth);
      a.biology
          .cell(a.grid(level.dimension().location().toString()).cellAt(x, y, z))
          .add(CellResources.Resource.DETRITUS, birth.mass());
      return true;
    }
    var child = ShoreContent.CREATURES.get(birth.morph()).get().create(level);
    if (child == null) return false;
    child.setUUID(birth.id());
    child.ecosystemId = a.id;
    child.born(birth.genome(), brood.mother, birth.mass());
    child.fatherId = brood.sexual ? brood.father : null;
    child.birthBroodId = brood.id;
    boolean placed = false;
    for (int i = 0; i < 16; i++) {
      double angle = (i + birth.index() * 3) * Math.PI / 4, radius = .3 + (i / 8) * .35;
      double px = x + Math.cos(angle) * radius, pz = z + Math.sin(angle) * radius;
      if (!a.contains(px, y, pz) || !level.hasChunkAt(BlockPos.containing(px, y, pz))) continue;
      child.setPos(px, y, pz);
      if (level.noCollision(child, child.getBoundingBox())) {
        placed = true;
        break;
      }
    }
    if (!placed) {
      child.discard();
      return false;
    }
    brood.consume(birth);
    if (!level.addFreshEntity(child)) {
      a.biology
          .cell(a.grid(level.dimension().location().toString()).cellAt(x, y, z))
          .add(CellResources.Resource.DETRITUS, birth.mass());
      return true;
    }
    EcosystemData.get(level).register(child);
    com.taremon.shores.inspection.ShoreObservations.observe(level, a, child);
    if (level.getEntity(brood.mother) instanceof com.taremon.shores.entity.ArticulatedBody parent)
      parent.wellbeingEvent(8);
    if (brood.sexual
        && brood.father != null
        && level.getEntity(brood.father)
            instanceof com.taremon.shores.entity.ArticulatedBody parent) parent.wellbeingEvent(8);
    a.log(
        a.clock.now(),
        "HATCH " + child.label() + " BABY mother=" + brood.mother + " brood=" + brood.id);
    EcosystemData.get(level).setDirty();
    return true;
  }
}
