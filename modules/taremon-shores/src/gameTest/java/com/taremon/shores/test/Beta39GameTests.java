package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_beta39_qa")
@PrefixGameTestTemplate(false)
public final class Beta39GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 40)
  public static void completedGullExplorationInspectsInsteadOfSleeping(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    l.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 2);
    l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    var data = EcosystemData.get(l);
    var a = data.add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    a.clock.advance(l.getGameTime() + 1, true);
    var e = ShoreContent.GULL.get().create(l);
    e.ecosystemId = a.id;
    e.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
    e.setOnGround(true);
    l.addFreshEntity(e);
    var t = e.saveWithoutId(new CompoundTag());
    t.putString("Action", "FLIGHT");
    t.putString("BiologicalIntent", "EXPLORE");
    t.putString("RouteIntent", "EXPLORE");
    t.putDouble("GoalX", e.getX());
    t.putDouble("GoalY", e.getY());
    t.putDouble("GoalZ", e.getZ());
    var route = new net.minecraft.nbt.ListTag();
    var waypoint = new CompoundTag();
    waypoint.putDouble("X", e.getX());
    waypoint.putDouble("Y", e.getY());
    waypoint.putDouble("Z", e.getZ());
    route.add(waypoint);
    t.put("FlightRoute", route);
    e.load(t);
    try {
      var dt = com.taremon.shores.entity.FlightBody.class.getDeclaredField("delta");
      dt.setAccessible(true);
      dt.setInt(e, 1);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
    e.travel(net.minecraft.world.phys.Vec3.ZERO);
    h.assertTrue(
        e.action().equals("INSPECT") && e.visualAction().equals("INSPECT"),
        "Route arrival cannot leave a sleeping pose while inspecting");
    h.assertTrue(
        e.biologicalIntent().isEmpty(),
        "Completed exploration commitment no longer reported as active");
    e.discard();
    data.remove(l, a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 40)
  public static void bothCnidarianMorphsSufferHypoxiaAndDieWithPaidRemains(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++)
        for (int y = -1; y <= 2; y++)
          l.setBlock(
              p.offset(x, y, z), (y == -1 ? Blocks.SAND : Blocks.WATER).defaultBlockState(), 2);
    var data = EcosystemData.get(l);
    var a = data.add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    a.spatial(l).request(0);
    var c = a.biology.cell(0);
    h.assertTrue(
        c.aquatic && c.oxygenKnown && c.oxygen == BiologyRates.get("initial_oxygen"),
        "Real new Anchor scan preserves initial water oxygen");
    for (var morph : CnidarianMorph.values()) {
      var e = ShoreContent.CNIDARIAN.get().create(l);
      e.genetics.set(Genome17.baseline());
      e.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
      e.initialize(a, morph, true);
      if (morph == CnidarianMorph.ANEMONE) e.attachment().substrate(p.below().asLong());
      l.addFreshEntity(e);
      var physiology = AnimalPhysiology.of(morph.name());
      double day = AnimalPhysiology.day(a), resilience = e.genetics.profile().resilience();
      c.oxygen = physiology.criticalOxygen() * .5 / e.genetics.profile().oxygenTolerance();
      c.zoo = 100;
      e.cycle.metabolism.reserve = 1;
      double condition = e.cycle.condition, energy = e.cycle.energy;
      e.cycle.tick(e, l, a, 200);
      h.assertTrue(e.cycle.stress > 0 && e.cycle.condition == condition
              && e.cycle.energy < energy && e.isAlive(),
          "Fresh partial hypoxia has a real effect without skipping the authored grace period: " + morph);
      // Continue an already exposed animal at the actual species/day boundary.
      // Neither production rates nor wall-clock GameTest timeout are shortened.
      e.cycle.stress = day * physiology.anoxiaGraceDays() * resilience;
      e.cycle.tick(e, l, a, 200);
      h.assertTrue(
          e.cycle.condition < condition && e.cycle.stress > 0 && e.isAlive(),
          "Partial hypoxia affects living " + morph);
      var saved = e.saveWithoutId(new CompoundTag());
      var copy = ShoreContent.CNIDARIAN.get().create(l);
      copy.load(saved);
      h.assertTrue(
          copy.cycle.condition == e.cycle.condition && copy.cycle.stress == e.cycle.stress,
          "Hypoxia damage/stress survive reload " + morph);
      double frozen = e.cycle.stress;
      e.cycle.tick(e, l, a, 0);
      h.assertTrue(frozen == e.cycle.stress, "Pause cannot progress damage");
      c.oxygen = 0;
      double before = c.mass() + e.cycle.mass();
      int depletionSteps = (int) Math.ceil(day * physiology.depletedDays() * resilience / 200) + 1;
      for (int i = 0; i < depletionSteps && !e.isRemoved(); i++) e.cycle.tick(e, l, a, 200);
      h.assertTrue(e.isRemoved(), "Prolonged anoxia kills " + morph);
      double remains =
          l
              .getEntitiesOfClass(
                  com.taremon.shores.entity.CarcassEntity.class, e.getBoundingBox().inflate(2))
              .stream()
              .mapToDouble(com.taremon.shores.entity.CarcassEntity::mass)
              .sum();
      h.assertTrue(
          Math.abs(before - c.mass() - remains) < 1e-7,
          "Finite death returns all paid matter " + morph);
      for (var carcass :
          l.getEntitiesOfClass(
              com.taremon.shores.entity.CarcassEntity.class, e.getBoundingBox().inflate(2)))
        carcass.discard();
    }
    data.remove(l, a.pos);
    h.succeed();
  }
}

