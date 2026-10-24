package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.MetabolicBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Paid carried-brood executor, selected by the existing Utility pipeline, not a second scorer. */
public final class CarriedBroodCourtship {
  private CarriedBroodCourtship() {}

  public static boolean ready(BiologicalOrganism b) {
    if (!(b instanceof BroodCarrier)
        || !(b instanceof Entity e)
        || !e.isAlive()
        || b.morph().guild() != ShoreGuilds.CRAB
        || b.lifeHistoryState().stage() != AnimalLifeHistory.AgeStage.ADULT
        || b.reproductionState().fertilized) return false;
    if (b.reproductionState().brood != null
        && e.level() instanceof ServerLevel l
        && l.getEntity(b.reproductionState().brood) instanceof EggClutchEntity clutch
        && clutch.carried()) return false;
    return reserve(b) >= (b.lifeHistoryState().sex() == AnimalLifeHistory.Sex.FEMALE ? .8 : .2);
  }

  public static boolean compatible(BiologicalOrganism a, BiologicalOrganism b) {
    return a != b
        && ready(a)
        && ready(b)
        && a.lifeHistoryState().sex() != b.lifeHistoryState().sex()
        && a.anchorId() != null
        && a.anchorId().equals(b.anchorId())
        && !chosenOther(a, b)
        && !chosenOther(b, a);
  }

  private static boolean chosenOther(BiologicalOrganism a, BiologicalOrganism offered) {
    var r = a.reproductionState();
    if (r.mate == null
        || r.mate.equals(offered.ecologicalId())
        || !(a instanceof Entity e)
        || !(e.level() instanceof ServerLevel l)) return false;
    return l.getEntity(r.mate) instanceof BiologicalOrganism chosen
        && ready(chosen)
        && a.ecologicalId().equals(chosen.reproductionState().mate)
        && e.distanceToSqr((Entity) chosen) <= 64;
  }

  public static boolean accept(BiologicalOrganism a, BiologicalOrganism offered) {
    if (!compatible(a, offered)) return false;
    if (!offered.ecologicalId().equals(a.reproductionState().mate))
      a.reproductionState().courtshipStarted = 0;
    a.reproductionState().mate = offered.ecologicalId();
    return true;
  }

  public static boolean step(BiologicalOrganism a, BiologicalOrganism b) {
    if (!compatible(a, b)
        || !(a instanceof Entity e)
        || !(b instanceof Entity mate)
        || !(e.level() instanceof ServerLevel l)
        || !((net.minecraft.world.entity.LivingEntity) e).hasLineOfSight(mate)) return false;
    if (!accept(a, b)) return false;
    var r = a.reproductionState();
    if (!a.ecologicalId().equals(b.reproductionState().mate)) {
      r.courtshipStarted = 0;
      if (e.distanceToSqr(mate) > 2.25) move(a, mate.position());
      else stop(a);
      pose(a, "COURTSHIP_APPROACH");
      return true;
    }
    if (!e.getBoundingBox().inflate(.12).intersects(mate.getBoundingBox())) {
      r.courtshipStarted = 0;
      move(a, mate.position());
      return true;
    }
    stop(a);
    stop(b);
    pose(a, "COURTSHIP");
    pose(b, "RECEPTIVE");
    if (r.courtshipStarted == 0) {
      r.courtshipStarted = Math.max(1, a.ecologicalAge());
      return true;
    }
    if (a.ecologicalAge() - r.courtshipStarted < 200) return true;
    var mother = a.lifeHistoryState().sex() == AnimalLifeHistory.Sex.FEMALE ? a : b;
    var father = mother == a ? b : a;
    // Ready/contact are rechecked before this single, finite transfer. No cooldown or stat
    // thresholds.
    metabolism(mother).reserve -= .8;
    metabolism(father).reserve -= .2;
    boolean maleIncubation =
        mother
                .capabilities()
                .has(
                    com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag
                        .PATERNAL_INCUBATION)
            || father
                .capabilities()
                .has(
                    com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag
                        .PATERNAL_INCUBATION);
    var carrier = maleIncubation ? father : mother;
    var donor = carrier == mother ? father : mother;
    carrier.reproductionState().reservedMass = 1;
    carrier
        .reproductionState()
        .fertilize(donor.geneticState().genome(), donor.ecologicalId(), false);
    donor.reproductionState().completed(donor.ecologicalAge(), null);
    PsychologyAwareness.reproduction(carrier, "COURT");
    PsychologyAwareness.reproduction(donor, "COURT");
    ((BroodCarrier) mother).broodEmission();
    ((BroodCarrier) father).broodEmission();
    reward(mother);
    reward(father);
    pose(carrier, "INSEMINATED");
    pose(donor, "REST");
    EcosystemData.get(l).setDirty();
    return true;
  }

  private static AnimalMetabolism metabolism(BiologicalOrganism b) {
    return ((BroodCarrier) b).broodMetabolism();
  }

  private static double reserve(BiologicalOrganism b) {
    return metabolism(b).reserve;
  }

  private static void move(BiologicalOrganism b, net.minecraft.world.phys.Vec3 p) {
    ((BroodCarrier) b).broodMove(p);
  }

  private static void stop(BiologicalOrganism b) {
    ((BroodCarrier) b).broodStop();
  }

  private static void pose(BiologicalOrganism b, String state) {
    ((BroodCarrier) b).broodPose(state);
  }

  private static void reward(BiologicalOrganism b) {
    ((BroodCarrier) b).broodReward();
  }
}
