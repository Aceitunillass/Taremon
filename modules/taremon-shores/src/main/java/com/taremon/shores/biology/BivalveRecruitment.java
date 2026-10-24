package com.taremon.shores.biology;

import com.taremon.shores.ecology.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Two local aggregate brood updates per world tick, independent of simulation multiplier. */
public final class BivalveRecruitment {
  private int cursor;
  public int workThisTick;

  public void tick(ServerLevel level, EcosystemData.Anchor a) {
    workThisTick = 0;
    if (a.paused() || a.clock.deltaUnits() == 0) return;
    var list = List.copyOf(a.biology.bivalveBroods());
    for (int i = 0; i < Math.min(2, list.size()); i++) {
      var egg = list.get(Math.floorMod(cursor++, list.size()));
      workThisTick++;
      var brood = egg.brood;
      double dt = Math.max(0, (a.clock.units() - brood.lastUnits) / 2.);
      brood.lastUnits = a.clock.units();
      var in = a.spatial(level).request(egg.cell);
      if (in == null || !in.loaded || in.dirty) continue;
      double x = a.pos.getX() + egg.x, y = a.pos.getY() + egg.y, z = a.pos.getZ() + egg.z;
      var weights = HatchingEnvironment.weights(level, a, brood, x, y, z);
      double suitability =
          weights.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
      brood.advance(dt, suitability);
      if (brood.age > 72000) {
        a.biology.cell(egg.cell).add(CellResources.Resource.DETRITUS, brood.mass);
        a.biology.removeBivalveBrood(brood.id);
        continue;
      }
      var birth = brood.next(weights);
      if (birth.isPresent()) AnimalBirth.spawn(level, a, brood, birth.get(), x, y, z);
      if (brood.consumed >= brood.eggs) a.biology.removeBivalveBrood(brood.id);
      else a.biology.cell(egg.cell).revision++;
    }
  }
}
