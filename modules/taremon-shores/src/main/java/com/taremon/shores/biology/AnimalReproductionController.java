package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Runs only inside the animal's bounded decision gate. Contact and real paid reserves are mandatory. */
public final class AnimalReproductionController {
  private AnimalReproductionController() {}

  public static boolean ready(ArticulatedBody c) {
    if (c.reproduction.brood != null
        && c.level() instanceof ServerLevel sl
        && sl.getEntity(c.reproduction.brood) instanceof EggClutchEntity clutch
        && clutch.carried()) return false;
    return c.isAlive()
        && c.reproduction.ready(
            c.age,
            c.lifeHistory,
            c.hunger / 1000.,
            c.energy / 1000.,
            c.getHealth() / c.getMaxHealth(),
            0,
            c.metabolism.reserve,
            c.habitatSuitability().score());
  }

  private static String clip(ArticulatedBody c) {
    return c.morph().bivalve()
        ? "courtship"
        : c.morph() == ShoreMorph.CHONKY_SHRIMP
            ? "courtship"
            : c.morph() == ShoreMorph.HERMIT_CRAB ? "courtship" : "courtship";
  }

  public static boolean decide(ArticulatedBody c, EcosystemData.Anchor a) {
    return decide(c, a, null);
  }

  public static boolean decide(
      ArticulatedBody c, EcosystemData.Anchor a, SpatialEcosystem.Support selectedSupport) {
    if (!(c.level() instanceof ServerLevel level) || !c.reproductiveSafe()) return false;
    var r = c.reproduction;
    if (r.fertilized) {
      if (r.gestation < 600) return false;
      return lay(c, a, level, selectedSupport);
    }
    var mate =
        r.mate != null && level.getEntity(r.mate) instanceof ArticulatedBody other ? other : null;
    // Readiness can disappear after commitment; release reciprocal unpaid links.
    if (!ready(c)
        || mate == null
        || !ready(mate)
        || !c.morph().sameBreedingMorph(mate.morph())
        || !c.hasLineOfSight(mate)
        || !a.id.equals(mate.ecosystemId)) {
      cancelCourt(c, mate);
      return false;
    }
    if (!c.getUUID().equals(mate.reproduction.mate)) {
      if (!c.state().equals("COURTSHIP_APPROACH") && mate.reproduction.mate == null)
        mate.presentation(com.taremon.shores.ecology.AnimationCue.OBSERVE);
      if (c.distanceToSqr(mate) > 2.25) c.reproductiveMove(mate.position());
      else c.reproductiveStop();
      c.setState(
          "COURTSHIP_APPROACH", "courtship", "Display to recipient; await her selected partner");
      r.courtshipStarted = 0;
      return true;
    }
    if (!mate.getUUID().equals(r.mate)) {
      r.mate = mate.getUUID();
      r.courtshipStarted = 0;
    }
    if (!c.getBoundingBox().inflate(.12).intersects(mate.getBoundingBox())) {
      r.courtshipStarted = 0;
      c.reproductiveMove(mate.position());
      c.setState(
          "COURTSHIP_APPROACH",
          c.morph().bivalve()
              ? "foot_walk"
              : c.morph().guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk",
          "Approach a receptive adult; fertilization requires contact");
      return true;
    }
    c.reproductiveStop();
    mate.reproductiveStop();
    c.setState(
        "COURTSHIP", clip(c), "Physical courtship; continuous utility determines continuation");
    mate.setState(
        "RECEPTIVE",
        clip(mate),
        "Accepting contact courtship while adult and physiologically available");
    if (r.courtshipStarted == 0) {
      r.courtshipStarted = c.age;
      return true;
    }
    if (c.age - r.courtshipStarted < 200) return true;
    ArticulatedBody
        mother =
            c.lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE
                ? c
                : mate.lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE
                    ? mate
                    : c.getUUID().compareTo(mate.getUUID()) > 0 ? c : mate,
        father = mother == c ? mate : c;
    if (mother.metabolism.reserve < .8 || father.metabolism.reserve < .2) {
      cancelCourt(c, mate);
      return false;
    }
    mother.metabolism.reserve -= .8;
    father.metabolism.reserve -= .2;
    mother.energy = Math.max(0, mother.energy - 20);
    father.energy = Math.max(0, father.energy - 20);
    mother.reproduction.reservedMass = 1;
    mother.reproduction.fertilize(father.genetics.genome(), father.getUUID(), false);
    father.reproduction.completed(father.age, null);
    PsychologyAwareness.reproduction(mother, "COURT");
    PsychologyAwareness.reproduction(father, "COURT");
    mother.wellbeingEvent(30);
    father.wellbeingEvent(30);
    father.setState(
        "IDLE", "idle", "Contact courtship completed; paid fertilization retained by mother");
    mother.setState(
        "INSEMINATED",
        clip(mother),
        "Paid biparental fertilization; persistent brood develops internally");
    EcosystemData.get(level).setDirty();
    return true;
  }

  /** Cancel only an unpaid contact attempt, never an internal paid brood. */
  public static void cancelCourt(ArticulatedBody c, ArticulatedBody mate) {
    for (var animal :
        mate != null && c.getUUID().equals(mate.reproduction.mate) ? List.of(c, mate) : List.of(c))
      if (!animal.reproduction.fertilized) {
        animal.reproduction.mate = null;
        animal.reproduction.courtshipStarted = 0;
        if (Set.of("COURTSHIP", "RECEPTIVE", "COURTSHIP_APPROACH").contains(animal.state())) {
          animal.presentation(com.taremon.shores.ecology.AnimationCue.REJECT);
          animal.reproductiveStop();
          animal.setState(
              "IDLE",
              "idle",
              "Contact courtship ended without sufficient paid reproductive tissue");
        }
      }
  }

  /** Include the actual support under the animal even when it crosses a 3D-cell boundary. */
  public static SpatialEcosystem.Support localLaySupport(
      ArticulatedBody c, EcosystemData.Anchor a, ServerLevel level) {
    var block = BlockPos.containing(c.getX(), c.getY() - .05, c.getZ());
    if (!level.hasChunkAt(block)) return null;
    var state = level.getBlockState(block);
    var shape = state.getCollisionShape(level, block);
    if (com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(state) == 0
        || shape.isEmpty()
        || !level.getFluidState(block.above()).is(net.minecraft.tags.FluidTags.WATER)) return null;
    double y = block.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    if (Math.abs(c.getY() - y) > .1) return null;
    return new SpatialEcosystem.Support(
        block.asLong(),
        block.above().asLong(),
        net.minecraft.core.Direction.UP.ordinal(),
        block.getX() + .5 - a.pos.getX(),
        y - a.pos.getY(),
        block.getZ() + .5 - a.pos.getZ());
  }

  public static SpatialEcosystem.Support findLaySupport(
      ArticulatedBody c, EcosystemData.Anchor a, ServerLevel level) {
    long key = a.grid(level.dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var support = c.morph().bivalve() ? localLaySupport(c, a, level) : null;
    if (support != null) return support;
    var in = a.spatial(level).request(key);
    if (in == null || !in.loaded || in.dirty) return null;
    return in.supports.stream()
        .limit(18)
        .filter(s -> !c.morph().bivalve() || s.face() == net.minecraft.core.Direction.UP.ordinal())
        .min(
            Comparator.comparingDouble(
                s ->
                    c.position()
                        .distanceToSqr(
                            new Vec3(
                                a.pos.getX() + s.x(), a.pos.getY() + s.y(), a.pos.getZ() + s.z()))))
        .orElse(null);
  }

  private static boolean lay(
      ArticulatedBody c,
      EcosystemData.Anchor a,
      ServerLevel level,
      SpatialEcosystem.Support support) {
    if (!(c.reproduction.reservedMass > 0)
        || !Double.isFinite(c.reproduction.reservedMass)
        || !c.reproduction.asexual && c.reproduction.donor == null) return true;
    long key = a.grid(level.dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    if (support == null && c.decisionState().commitment.action().isEmpty())
      support = findLaySupport(c, a, level);
    if (support == null) {
      c.reproductiveStop();
      c.setState("LAY_WAIT", "idle", "Retain fertilized brood; no loaded reachable laying surface");
      return true;
    }
    Vec3 position =
        new Vec3(
            a.pos.getX() + support.x(), a.pos.getY() + support.y(), a.pos.getZ() + support.z());
    if (c.position().distanceToSqr(position) > 1) {
      c.reproductiveMove(position);
      c.setState(
          "LAY_APPROACH",
          c.morph().bivalve()
              ? "foot_walk"
              : c.morph().guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk",
          "Reach a loaded local substrate before depositing the brood");
      return true;
    }
    var r = c.reproduction;
    var kind =
        c.morph().bivalve()
            ? BroodRecord.Kind.BIVALVE
            : c.morph().guild == ShoreGuilds.GASTROPOD
                ? BroodRecord.Kind.GASTROPOD
                : c.morph() == ShoreMorph.HERMIT_CRAB
                    ? BroodRecord.Kind.HERMIT
                    : BroodRecord.Kind.CHONKY;
    int count =
        r.asexual
            ? 1
            : Math.max(2, Math.min(6, (int) Math.floor(4 * c.genetics.profile().fertility())));
    boolean maleCarrier =
        c.morph().guild == ShoreGuilds.CRAB && c.lifeHistory.sex() == AnimalLifeHistory.Sex.MALE;
    var brood =
        new BroodRecord(
            UUID.randomUUID(),
            maleCarrier ? r.mate : c.getUUID(),
            maleCarrier ? c.getUUID() : r.mate,
            kind,
            maleCarrier ? r.donor : c.genetics.genome(),
            maleCarrier ? c.genetics.genome() : r.donor,
            count,
            r.reservedMass,
            !r.asexual);
    if (c.morph().shrimp()) brood.retainMorph(c.morph());
    brood.lastUnits = a.clock.units();
    boolean placed;
    if (kind == BroodRecord.Kind.BIVALVE)
      placed =
          a.biology.addBivalveBrood(
              new BivalveEggBiomass(
                  brood,
                  key,
                  position.x - a.pos.getX(),
                  position.y - a.pos.getY(),
                  position.z - a.pos.getZ()));
    else {
      var type =
          kind == BroodRecord.Kind.GASTROPOD
              ? ShoreContent.GASTROPOD_EGG_MASS
              : kind == BroodRecord.Kind.HERMIT
                  ? ShoreContent.HERMIT_EGG_CLUTCH
                  : ShoreContent.CHONKY_EGG_CLUTCH;
      var egg = type.get().create(level);
      if (egg == null) return false;
      egg.initialize(
          a,
          brood,
          BlockPos.of(support.block()),
          support.face(),
          position.x,
          position.y,
          position.z);
      placed = level.addFreshEntity(egg);
      if (!placed) a.participants.remove(egg.getUUID());
      else if (kind == BroodRecord.Kind.HERMIT || kind == BroodRecord.Kind.CHONKY) egg.carryBy(c);
    }
    if (!placed) return false;
    r.completed(c.age, brood.id);
    c.wellbeingEvent(10);
    c.reproductiveStop();
    c.setState("LAY_BROOD", "lay_brood", "Deposited paid persistent brood " + brood.id);
    c.log("BROOD_LAID " + kind + " eggs=" + count + " mass=" + brood.mass);
    EcosystemData.get(level).setDirty();
    return true;
  }
}
