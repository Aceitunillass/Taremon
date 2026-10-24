package com.taremon.shores.test;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.ai.GoalExecution;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.fauna.FaunaMorph;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_save6_qa")
@PrefixGameTestTemplate(false)
public final class EcologyRecoveryGameTests {
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void healthyFreeSymbiontsCanChooseAnActualNearbyHost(GameTestHelper h) {
    Reef327GameTests.symbiontCycle(h, true);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void gullActuallyFindsAndUsesAnObservedFreshwaterBank(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var p = a.pos.above(5);
    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
      h.getLevel().setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
    var water = p.east(2);
    h.getLevel().setBlock(water, Blocks.WATER.defaultBlockState(), 2);
    var cell = a.biology.cell(a.grid(h.getLevel().dimension().location().toString())
        .cellAt(water.getX() + .5, water.getY() + .5, water.getZ() + .5));
    cell.known = cell.aquatic = true; cell.salinity = 0;
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(Vec3.atBottomCenterOf(p)); gull.setYRot(-90);
    gull.hydrationState().water = .1; h.getLevel().addFreshEntity(gull); a.participants.register(gull);
    for (int n = 0; n < 42; n++) Reef327GameTests.call(gull, "senseDrinkingWater", new Class[] {
      net.minecraft.server.level.ServerLevel.class, com.taremon.shores.ecology.EcosystemData.Anchor.class
    }, h.getLevel(), a);
    h.assertTrue(water.equals(Prerelease01GameTests.get(gull, "drinkingWater")),
        "Bounded local vision must find the actual freshwater source");
    var bank = (Vec3) Prerelease01GameTests.get(gull, "drinkingPerch");
    h.assertTrue(bank != null, "Observed source has an accessible dry bank");
    gull.setPos(bank); Reef327GameTests.field(gull, "intent", "DRINK");
    gull.state("DRINK", "QA observed freshwater contact");
    Reef327GameTests.field(gull, "delta", 20);
    Reef327GameTests.call(gull, "tickHydration", new Class[] {
      net.minecraft.server.level.ServerLevel.class, com.taremon.shores.ecology.EcosystemData.Anchor.class
    }, h.getLevel(), a);
    h.assertTrue(gull.hydrationState().water > .17, "Real bank contact must restore water");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void fractionalNutritionSurvivesReload(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(Vec3.atCenterOf(a.pos)); gull.hunger = 1000;
    Reef327GameTests.call(gull, "ingestOwn", new Class[] {double.class}, .00075);
    var copy = ShoreContent.GULL.get().create(h.getLevel());
    copy.load(gull.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    Reef327GameTests.call(copy, "ingestOwn", new Class[] {double.class}, .00075);
    h.assertTrue(copy.hunger == 999, "Two fractional bites across reload must count once");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void edibleFoodKeepsAttentionInAClutteredLocalEcosystem(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Vec3.atBottomCenterOf(a.pos.above(5));
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(at); gull.setYRot(0);
    gull.setUUID(new java.util.UUID(0, 0));
    gull.hunger = 950; gull.energy = 900;
    h.getLevel().addFreshEntity(gull); a.participants.register(gull);
    var meal = Feeding019GameTests.corpse(h, a, at.add(0, 0, 5));
    for (int n = 0; n < 40; n++) {
      var sym = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
      sym.setPos(at.add((n % 5 - 2) * .12, 0, .5 + (n / 5) * .1));
      sym.initialize(a, .01); h.getLevel().addFreshEntity(sym); a.participants.register(sym);
    }
    var proposals = (java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>)
        Reef327GameTests.call(gull, "senseGull", new Class[] {
          net.minecraft.server.level.ServerLevel.class, com.taremon.shores.ecology.EcosystemData.Anchor.class
        }, h.getLevel(), a);
    h.assertTrue(proposals.stream().anyMatch(c -> c.action().equals("HUNT") && c.allowed()
        && c.target().equals(meal.getUUID().toString())),
        "Visible edible food must keep a focal slot among forty non-food organisms");
    gull.setPos(at.add(0, 0, 4.5));
    Reef327GameTests.field(gull, "preyId", meal.getUUID());
    double before = meal.mass(); int hunger = gull.hunger;
    Reef327GameTests.call(gull, "hunt", new Class[] {
      net.minecraft.server.level.ServerLevel.class, com.taremon.shores.ecology.EcosystemData.Anchor.class, boolean.class
    }, h.getLevel(), a, false);
    h.assertTrue(meal.mass() < before && gull.hunger < hunger,
        "The observed meal must transfer finite tissue, rather than only show an eating pose");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void repeatedSmallMealsActuallyReduceGullHunger(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(Vec3.atCenterOf(a.pos));
    gull.hunger = 1000; h.getLevel().addFreshEntity(gull); a.participants.register(gull);
    for (int n = 0; n < 1000; n++)
      Reef327GameTests.call(gull, "ingestOwn", new Class[] {double.class}, .0005);
    h.assertTrue(Math.abs(gull.hunger - 600) <= 1,
        "Half a unit of paid tissue has the same nutrition in small bites: " + gull.hunger);
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void missingMotorWaypointStillDetectsAnUnreachableEntity(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var prey = Coordinated019GameTests.creature(h, a, ShoreMorph.PRAWN, at.add(7, 0, 0));
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(at); h.getLevel().addFreshEntity(gull); a.participants.register(gull);
    var shrimp = Coordinated019GameTests.creature(h, a, ShoreMorph.CHONKY_SHRIMP, at);
    var hag = Coordinated019GameTests.expansion(h, a, FaunaMorph.HAGFISH, at);
    for (var body : java.util.List.of(gull, shrimp, hag)) {
      var animal = (BiologicalOrganism) body;
      var state = animal.decisionState();
      state.commitment = new UtilityEngine.Commitment("HUNT", new TargetKey.EntityTarget(prey.getUUID()), 0, 1);
      AnimalBehavior.pulse(body, animal, null, .25, () -> {}, why -> {});
      String clockName = body == gull ? "clock" : body == shrimp ? "simulationTime" : "simulation";
      var clock = (SimulationTime) Prerelease01GameTests.get(body, clockName);
      clock.restore(400);
      AnimalBehavior.pulse(body, animal, null, .25, () -> {}, why -> {});
      clock.restore(800);
      var result = AnimalBehavior.pulse(body, animal, null, .25, () -> {}, why -> {});
      h.assertTrue(result == GoalExecution.Status.FAILURE,
          "Distant entity with no motor waypoint must not count as contact: " + body.getType() + " time=" + animal.ecologicalTime() + " phase=" + state.brain.phase() + " outcome=" + state.lastOutcome + " body=" + body.getBoundingBox() + " prey=" + prey.getBoundingBox());
      h.assertTrue(state.lastOutcome != null && state.lastOutcome.kind() == ActionOutcome.Kind.FAIL_ROUTE,
          "Shared route failure must enter individual failure memory");
      body.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void airOpenToTheSkyIsNotAnExhaustedSealedCell(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var p = a.pos.above(5);
    TerrainFixture.ready(h.getLevel(), a);
    var c = a.biology.cell(a.grid(h.getLevel().dimension().location().toString())
        .cellAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5));
    c.airKnown = true; c.airVolume = 27; c.airOxygen = 0; Reef327GameTests.field(c, "initialAirApplied", true);
    h.assertTrue(h.getLevel().canSeeSky(p), "Fixture must actually be open to the sky");
    h.assertTrue(AtmosphericOxygen.inhale(h.getLevel(), a, Vec3.atCenterOf(p), .5) == .5,
        "A previously depleted local cell cannot remove the exterior atmosphere");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void sealedAirStillRequiresRealFiniteOxygen(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var p = a.pos.above(5);
    h.getLevel().setBlock(p.above(), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(h.getLevel().getBlockState(p.above()).is(Blocks.STONE), "Roof actually placed");
    h.assertTrue(h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) > p.getY(), "Roof blocks the heightmap column");
    TerrainFixture.ready(h.getLevel(), a);
    long key = a.grid(h.getLevel().dimension().location().toString())
        .cellAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
    a.spatial(h.getLevel()).request(key);
    var c = a.biology.cell(key);
    c.airKnown = true; c.airVolume = 1; c.airOxygen = .001; Reef327GameTests.field(c, "initialAirApplied", true);
    double first = AtmosphericOxygen.inhale(h.getLevel(), a, Vec3.atCenterOf(p), .5);
    double second = AtmosphericOxygen.inhale(h.getLevel(), a, Vec3.atCenterOf(p), .5);
    h.assertTrue(Math.abs(first - .1) < 1e-9 && second == 0,
        "A roofed finite cell must not receive invented oxygen: " + first + ", " + second);
    Reef327GameTests.done(h, a);
  }
}
