package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.environment.*;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_pr012_qa")
@PrefixGameTestTemplate(false)
public final class Physiology012GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_pr012_qa", timeoutTicks = 30)
  public static void allNewMorphsRetainReserveProtectionButEventuallyStarve(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var m : FaunaMorph.values()) {
      var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(Vec3.atCenterOf(a.pos));
      e.metabolism.reserve = .25;
      Prerelease01GameTests.set(e, "hunger", 1.);
      float hp = e.getHealth();
      Reef327GameTests.call(e, "advanceHunger", new Class[] {double.class}, 10000.);
      h.assertTrue(e.getHealth() == hp, "Existing reserve protects " + m);
      e.metabolism.reserve = 0;
      Reef327GameTests.call(
          e,
          "advanceHunger",
          new Class[] {double.class},
          AnimalPhysiology.day(a)
              * AnimalPhysiology.of(m.name()).depletedDays()
              * e.genetics.profile().resilience()
              * 1.1);
      h.assertTrue(e.getHealth() < hp, "Depleted finite reserve eventually damages " + m);
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr012_qa", timeoutTicks = 30)
  public static void coastalReserveAndStarvationAreIndependentOfHungerBar(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(Vec3.atCenterOf(a.pos));
    e.hunger = 1000;
    e.metabolism.reserve = .25;
    Prerelease01GameTests.set(e, "simulationDelta", 1000);
    float hp = e.getHealth();
    Reef327GameTests.call(e, "tickStarvation", new Class[] {});
    h.assertTrue(e.getHealth() == hp, "Hungry with actual reserves survives");
    e.metabolism.reserve = 0;
    Prerelease01GameTests.set(
        e,
        "simulationDelta",
        (int)
            (AnimalPhysiology.day(a)
                * AnimalPhysiology.BIVALVE.depletedDays()
                * e.genetics.profile().resilience()
                * 1.1));
    Reef327GameTests.call(e, "tickStarvation", new Class[] {});
    h.assertTrue(e.getHealth() < hp, "Actual depletion has a finite deprivation interval");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr012_qa", timeoutTicks = 300)
  public static void actualSurveyAndPausedDebugRefillAreFiniteAndBudgeted(GameTestHelper h) {
    var l = h.getLevel();
    var pos = h.absolutePos(new BlockPos(3, 3, 3));
    var a = EcosystemData.get(l).add(pos, new AnchorGeometry(AnchorShape.CUBE, 3, 1));
    h.assertTrue(a != null, "Small real test Anchor");
    a.simulationRate(0);
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++) {
        l.setBlock(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        l.setBlock(pos.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
        l.setBlock(pos.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 2);
      }
    TerrainFixture.ready(l, a);
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    var sp = a.spatial(l);
    sp.request(key);
    var c = a.biology.cell(key);
    h.assertTrue(
        c.abiotic > 0 && c.detritus > 0, "First physical water survey receives finite matter");
    double initial = c.abiotic;
    c.abiotic = 0;
    c.detritus = 0;
    c.oxygen = .1;
    c.phyto = 3;
    c.zoo = 2;
    sp.invalidate(pos);
    sp.request(key);
    h.assertTrue(c.abiotic == 0, "Terrain resurvey does not refill");
    var submerged = AtmosphericOxygen.sample(l, a, Vec3.atCenterOf(pos));
    h.assertTrue(Double.isNaN(submerged.oxygen()), "Submerged mouths cannot inhale cell air");
    sp.requestInitialRefill();
    h.succeedWhen(
        () -> {
          h.assertTrue(
              sp.scansThisTick() <= BiologyRates.scanBudget(a.geometry),
              "Refill respects original scan budget");
          h.assertTrue(!sp.refillRunning(), "Wait for bounded job completion");
          h.assertTrue(
              c.abiotic >= initial && c.oxygen >= .85 && c.phyto == 3 && c.zoo == 2,
              "Paused top-up does not clone living organisms");
          var air = AtmosphericOxygen.sample(l, a, Vec3.atCenterOf(pos.above(3)));
          h.assertTrue(air.oxygen() > .9, "Actual air above surface is available");
          EcosystemData.get(l).remove(l, pos);
        });
  }
}
