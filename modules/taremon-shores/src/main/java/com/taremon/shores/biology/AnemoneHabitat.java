package com.taremon.shores.biology;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.ModularBody;
import net.minecraft.server.level.ServerLevel;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import java.util.*;

/** Derived living cover/refuge, not a new cell resource or mineral substrate. Rebuild at most once per 20 world ticks. */
public final class AnemoneHabitat {
  private long bucket = Long.MIN_VALUE;
  private final Map<Long, Double> cover = new HashMap<>();

  public void invalidate() {
    bucket = Long.MIN_VALUE;
  }

  public static double coverage(double body, double condition) {
    return CellResources.clamp(
        -Math.expm1(-Math.max(0, body) * CellResources.clamp(condition) / .4));
  }

  public double at(ServerLevel level, EcosystemData.Anchor anchor, long key) {
    long now = Math.floorDiv(level.getGameTime(), 20);
    if (now != bucket) {
      bucket = now;
      cover.clear();
      var grid = anchor.grid(level.dimension().location().toString());
      for (var b : anchor.participants.values())
        if (b instanceof ModularBody e
            && !e.isRemoved()
            && e.morph() == CnidarianMorph.ANEMONE
            && e.cycle.mode == ModularFeeding.LifeMode.POLYP
            && e.cycle.condition > 0
            && anchor.id.equals(e.anchorId())
            && level.hasChunkAt(e.blockPosition())
            && anchor.contains(e.getX(), e.getY(), e.getZ())) {
          long k = grid.cellAt(e.getX(), e.getY(), e.getZ());
          cover.merge(k, e.cycle.body * e.cycle.condition, Double::sum);
        }
      for (var b : anchor.participants.values())
        if (b instanceof com.taremon.shores.reef.ReefEchinodermEntity reef
            && reef.habitatCover() > 0
            && anchor.id.equals(reef.anchorId())
            && anchor.contains(reef.getX(), reef.getY(), reef.getZ())) {
          for (var u : reef.branches()) {
            var point =
                reef.world(
                    new net.minecraft.world.phys.Vec3(u.x() * .25, u.y() * .25, u.z() * .25));
            if (anchor.contains(point.x, point.y, point.z))
              cover.merge(
                  grid.cellAt(point.x, point.y, point.z),
                  reef.habitatCover() / reef.branches().size(),
                  Double::sum);
          }
        }
      cover.replaceAll((k, m) -> coverage(m, 1));
    }
    return cover.getOrDefault(key, 0.);
  }

  /** Read-only inspection: do not rebuild an Anchor-wide index from a HUD request. */
  public java.util.OptionalDouble cached(ServerLevel level, long key) {
    return bucket == Math.floorDiv(level.getGameTime(), 20)
        ? java.util.OptionalDouble.of(cover.getOrDefault(key, 0.))
        : java.util.OptionalDouble.empty();
  }

  public static double softBonus(SubstrateTraits trait, double cover) {
    return CellResources.clamp(cover)
        * switch (trait) {
          case BIOGENIC -> .65;
          case ROUGH -> .25;
          case POROUS -> .2;
          default -> 0;
        };
  }

  public static double any(long physical, long acceptable, double coral, double anemone) {
    double score = 0;
    for (var trait : SubstrateTraits.values())
      if ((acceptable & trait.bit) != 0)
        score =
            Math.max(
                score,
                CellResources.clamp(
                    com.taremon.shores.environment.CoralSubstrate.value(physical, trait, coral)
                        + softBonus(trait, anemone)));
    return score;
  }
}
