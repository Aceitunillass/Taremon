package com.taremon.shores.biology;

import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A small real flooded chamber excavated only in unoccupied soft sediment.
 * One block per existing decision pass; no area scan, chunk load, or invisible noclip. */
public final class ShrimpBurrow {
  private BlockPos chamber;
  private int excavated;
  private long retry;

  public boolean built() {
    return chamber != null && excavated >= 18;
  }

  public Vec3 site() {
    return chamber == null ? null : Vec3.atBottomCenterOf(chamber).add(0, .01, 0);
  }

  private static boolean soft(ServerLevel l, BlockPos p) {
    long mask =
        com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(l.getBlockState(p));
    return (mask
                & (com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR.bit
                    | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY.bit))
            != 0
        && !l.getBlockState(p).hasBlockEntity();
  }

  private BlockPos block(int i) {
    return chamber.offset(i % 3 - 1, i / 9, i / 3 % 3 - 1);
  }

  public boolean available(ArticulatedBody c, EcosystemData.Anchor a, long now) {
    return c.morph() == ShoreMorph.MANTIS_SHRIMP
        && !c.babyVisual()
        && a != null
        && c.threatLevel() <= .6
        && c.hungerScore() <= .8
        && c.energyScore() >= .3
        && (!built() && (chamber != null || now >= retry)
            || built()
                && (c.reproduction.fertilized || c.reproduction.brood != null || intruder(c)));
  }

  private boolean intruder(ArticulatedBody c) {
    if (!(c.level() instanceof ServerLevel l) || chamber == null) return false;
    var nearby =
        l.getEntities(
            c,
            new net.minecraft.world.phys.AABB(chamber).inflate(2),
            other ->
                other instanceof ArticulatedBody animal
                    && animal.isAlive()
                    && !animal.babyVisual()
                    && !c.relatedFamily(animal));
    return !com.taremon.anchorlib.biology.ai.LocalAttention.select(
            nearby,
            c.getUUID(),
            (long) c.ecologicalTime(),
            other -> 0,
            c::distanceToSqr,
            c::hasLineOfSight)
        .isEmpty();
  }

  public boolean decide(ArticulatedBody c, EcosystemData.Anchor a, long now) {
    if (c.morph() != ShoreMorph.MANTIS_SHRIMP
        || c.babyVisual()
        || a == null
        || !(c.level() instanceof ServerLevel l)
        || c.threatLevel() > .6
        || c.hungerScore() > .8
        || c.energyScore() < .3) return false;
    if (chamber == null) {
      if (now < retry) return false;
      retry = now + 400;
      var at = c.blockPosition().below(2);
      chamber = at;
      for (int i = 0; i < 18; i++) {
        var p = block(i);
        if (!a.contains(p.getX() + .5, p.getY(), p.getZ() + .5)
            || !l.hasChunkAt(p)
            || !soft(l, p)
            || !l.getEntities(
                    c,
                    new net.minecraft.world.phys.AABB(p),
                    e -> e instanceof net.minecraft.world.entity.LivingEntity)
                .isEmpty()) {
          chamber = null;
          return false;
        }
      }
      if (!EcosystemWater.water(l, Vec3.atCenterOf(at.above(2)))) {
        chamber = null;
        return false;
      }
    }
    if (!built()) {
      var p = block(17 - excavated);
      if (!l.hasChunkAt(p) || !soft(l, p)) {
        if (!l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
          chamber = null;
          excavated = 0;
          return false;
        }
      } else if (c.position().distanceToSqr(Vec3.atCenterOf(p)) > 12) {
        c.reproductiveMove(Vec3.atCenterOf(chamber.above(2)));
        return true;
      } else {
        l.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
        var cell =
            a.biology.cached(
                a.grid(l.dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ()));
        if (cell != null) c.metabolism.respire(cell, 1, 40);
        c.energy = Math.max(0, c.energy - 3);
        l.sendParticles(
            new net.minecraft.core.particles.BlockParticleOption(
                net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
            p.getX() + .5,
            p.getY() + .8,
            p.getZ() + .5,
            4,
            .12,
            .08,
            .12,
            .01);
      }
      excavated++;
      c.reproductiveStop();
      c.setState(
          "BURROW_CONSTRUCTION",
          "forage",
          "Excavating a loaded soft-sediment chamber, " + excavated + "/18");
      return true;
    }
    if (!l.hasChunkAt(chamber) || !EcosystemWater.water(l, site())) {
      chamber = null;
      excavated = 0;
      return false;
    }
    // Defend the actual refuge from a perceived non-family animal, including other morphs.
    for (var e :
        l.getEntities(
            c,
            new net.minecraft.world.phys.AABB(chamber).inflate(2),
            e ->
                e instanceof ArticulatedBody other
                    && other.isAlive()
                    && !c.relatedFamily(other)
                    && !other.babyVisual()))
      if (c.hasLineOfSight(e)
          && CoordinatedScene.begin(CoordinatedScene.Kind.MANTIS_DEFEND, c, e, null)) return true;
    if (c.reproduction.fertilized
        || c.reproduction.brood != null
            && l.getEntity(c.reproduction.brood) instanceof EggClutchEntity egg
            && egg.carried()) {
      if (c.position().distanceToSqr(site()) > .3) c.reproductiveMove(site());
      else {
        c.reproductiveStop();
        c.setState(
            "BROOD_CARE",
            "lay_brood",
            "Guarding and ventilating the real carried clutch inside its flooded burrow");
        // Laying must not cancel the approach, and must use this actual local support.
        if (c.reproduction.fertilized && c.reproduction.gestation >= 600)
          AnimalReproductionController.decide(
              c, a, AnimalReproductionController.localLaySupport(c, a, l));
      }
      return true;
    }
    return false;
  }

  public void save(CompoundTag t) {
    var b = new CompoundTag();
    if (chamber != null) b.putLong("Chamber", chamber.asLong());
    b.putInt("Excavated", excavated);
    b.putLong("Retry", retry);
    t.put("ShrimpBurrow", b);
  }

  public void load(CompoundTag t) {
    var b = t.getCompound("ShrimpBurrow");
    chamber = b.contains("Chamber") ? BlockPos.of(b.getLong("Chamber")) : null;
    excavated = Math.max(0, Math.min(18, b.getInt("Excavated")));
    retry = b.getLong("Retry");
  }
}
