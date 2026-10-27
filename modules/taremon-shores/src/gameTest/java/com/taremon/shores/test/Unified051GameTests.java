package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_unified051_qa")
@PrefixGameTestTemplate(false)
public class Unified051GameTests {
  private static void lowEnergy(Entity e) {
    try {
      Class<?> c = e.getClass();
      while (c != null) {
        try {
          var f = c.getDeclaredField("energy");
          f.setAccessible(true);
          if (f.getType() == int.class) f.setInt(e, 80);
          else f.setDouble(e, .08);
          return;
        } catch (NoSuchFieldException missing) {
          c = c.getSuperclass();
        }
      }
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_unified051_qa", timeoutTicks = 420)
  public static void allRegisteredAnimalBodiesActuallyPulseTheSharedBrain(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var animals = new ArrayList<Entity>();
    var states = new LinkedHashMap<String, BiologicalDecisionState>();
    int i = 0;
    for (var morph : ShoreMorph.values()) {
      var type = ShoreContent.CREATURES.get(morph);
      if (type == null) continue;
      var e = type.get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.genetics.set(Genome17.baseline());
      e.setPos(Vec3.atBottomCenterOf(a.pos).add((i % 5 - 2) * .7, 0, (i++ / 5 - 2) * .7));
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      lowEnergy(e);
      animals.add(e);
      states.put(morph.name(), e.decisionState());
    }
    for (var morph : FaunaMorph.values()) {
      var type = ShoreContent.FAUNA.get(morph);
      if (type == null) continue;
      var e = type.get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.geneticState().set(Genome17.baseline());
      e.setPos(Vec3.atBottomCenterOf(a.pos).add((i % 5 - 2) * .6, 0, (i++ % 4 - 2) * .6));
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      lowEnergy(e);
      animals.add(e);
      states.put(morph.name(), e.decisionState());
    }
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id;
    gull.genetics.set(Genome17.baseline());
    gull.setPos(Vec3.atBottomCenterOf(a.pos).add(0, 3, 0));
    h.getLevel().addFreshEntity(gull);
    a.participants.register(gull);
    lowEnergy(gull);
    animals.add(gull);
    states.put("GULL", gull.decisionState());
    for (var morph : CnidarianMorph.values()) {
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.setPos(Vec3.atBottomCenterOf(a.pos).add(1, 0, 1));
      e.initialize(a, morph, false);
      e.genetics.set(Genome17.baseline());
      e.cycle.energy = .08;
      e.cycle.hunger = .1;
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      animals.add(e);
      states.put("CNIDARIAN_" + morph.name(), e.decisionState());
    }
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(Vec3.atBottomCenterOf(a.pos).add(-1, 0, -1));
    sponge.initializeManual(a);
    sponge.genetics.set(Genome17.baseline());
    sponge.cycleStats(100, 80, 600);
    h.getLevel().addFreshEntity(sponge);
    a.participants.register(sponge);
    animals.add(sponge);
    states.put("SPONGE", sponge.decisionState());
    Movement019GameTests.resume(h, a);
    h.runAfterDelay(
        300,
        () -> {
          var missing =
              states.entrySet().stream()
                  .filter(entry -> entry.getValue().brain.pulses == 0)
                  .map(Map.Entry::getKey)
                  .toList();
          h.assertTrue(
              missing.isEmpty(),
              "Every registered animal adapter must run shared brain; missing=" + missing);
          System.out.println("UNIFIED_051_LIVE_COVERAGE " + states.keySet());
          for (var e : animals) {
            h.assertTrue(
                e instanceof com.taremon.anchorlib.biology.organism.Creature,
                "Every individual animal implements Creature, including colonies");
            var creature = (com.taremon.anchorlib.biology.organism.DecisionAgent) e;
            h.assertTrue(
                creature.capabilities().bits() != 0,
                "Capabilities present for " + creature.morph().id());
            e.discard();
          }
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_unified051_qa", timeoutTicks = 60)
  public static void builtMantisRefugeStillOffersDefenseWithoutAClutch(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var mantis = ShoreContent.CREATURES.get(ShoreMorph.MANTIS_SHRIMP).get().create(h.getLevel());
    mantis.ecosystemId = a.id;
    mantis.genetics.set(Genome17.baseline());
    mantis.setPos(Vec3.atBottomCenterOf(a.pos));
    var burrow = new ShrimpBurrow();
    var tag = new net.minecraft.nbt.CompoundTag();
    var state = new net.minecraft.nbt.CompoundTag();
    state.putLong("Chamber", a.pos.below(2).asLong());
    state.putInt("Excavated", 18);
    tag.put("ShrimpBurrow", state);
    burrow.load(tag);
    h.assertTrue(
        !burrow.available(mantis, a, 0), "Empty completed refuge does not monopolize Utility");
    var intruder = ShoreContent.CREATURES.get(ShoreMorph.CRAYFISH).get().create(h.getLevel());
    intruder.ecosystemId = a.id;
    intruder.setPos(mantis.position().add(.4, 0, 0));
    h.getLevel().addFreshEntity(intruder);
    h.succeedWhen(
        () -> {
          h.assertTrue(
              h.getLevel().getEntity(intruder.getUUID()) != null,
              "Wait for intruder to enter actual entity queries: removed=" + intruder.isRemoved()
                  + " reason=" + intruder.getRemovalReason() + " ticks=" + intruder.tickCount
                  + " loaded=" + h.getLevel().hasChunkAt(intruder.blockPosition()));
          h.assertTrue(
              burrow.available(mantis, a, 0),
              "Visible non-family intrusion offers defense even without eggs: built="
                  + burrow.built()
                  + " mantis baby="
                  + mantis.babyVisual()
                  + " h="
                  + mantis.hungerScore()
                  + " e="
                  + mantis.energyScore()
                  + " threat="
                  + mantis.threatLevel()
                  + " other="
                  + intruder.position()
                  + " bb="
                  + intruder.getBoundingBox()
                  + " alive="
                  + intruder.isAlive()
                  + " baby="
                  + intruder.babyVisual()
                  + " family="
                  + mantis.relatedFamily(intruder)
                  + " visible="
                  + mantis.hasLineOfSight(intruder)
                  + " nearby="
                  + h.getLevel()
                      .getEntities(
                          mantis,
                          new net.minecraft.world.phys.AABB(a.pos.below(2)).inflate(2),
                          entity -> true)
                      .size());
          mantis.discard();
          intruder.discard();
          Movement019GameTests.done(h, a);
        });
  }
}

