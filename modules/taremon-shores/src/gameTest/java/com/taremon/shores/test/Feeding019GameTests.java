package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_coordinated019_qa")
@PrefixGameTestTemplate(false)
public final class Feeding019GameTests {
  static void warm(GameTestHelper h, EcosystemData.Anchor a, Entity e) {
    var env = a.environment(h.getLevel());
    env.debugBudget();
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    env.cell(key);
    env.depth(key, true);
    var c = Reef327GameTests.cell(h, a, e);
    c.salinity = .5;
    c.detritus = 1;
    c.zoo = 0;
    Reef327GameTests.field(e, "hunger", .92);
    Reef327GameTests.field(e, "energy", .9);
    Reef327GameTests.field(e, "condition", .8);
    if (e instanceof MetabolicBody n) n.metabolism.reserve = .1;
    Reef327GameTests.call(
        e,
        "sense",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(
        ((MetabolicBody) e).biologicalSuitability().get("hardGate").getAsString().isEmpty(),
        "Production sensor has a loaded wet environment: "
            + ((MetabolicBody) e).biologicalSuitability());
  }

  static CarcassEntity corpse(GameTestHelper h, EcosystemData.Anchor a, Vec3 p) {
    var c = ShoreContent.CARCASS.get().create(h.getLevel());
    c.initializeFauna(a.id, UUID.randomUUID(), "forager_fish", 1);
    c.setPos(p);
    c.setPos(c.getX(), c.getY() + p.y - c.getBoundingBox().minY, c.getZ());
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    return c;
  }

  static void choose(GameTestHelper h, EcosystemData.Anchor a, MetabolicBody e) {
    Reef327GameTests.call(e, "choose", new Class[] {EcosystemData.Anchor.class}, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void realSensorFindsCadaverAndHungryHagfishChoosesItOverFallbackDetritus(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e =
        Coordinated019GameTests.expansion(
            h, a, FaunaMorph.HAGFISH, Coordinated019GameTests.center(a).add(0, .2, 0));
    var c = corpse(h, a, e.position().add(0, 0, 2));
    warm(h, a, e);
    choose(h, a, e);
    h.assertTrue(
        e.biologicalAction().equals("SCAVENGE")
            && e.biologicalTarget().contains(c.getUUID().toString()),
        "Real perception and Utility select the actual corpse, with local detritus also available: "
            + e.biologicalAction()
            + " "
            + e.biologicalDecision().debug());
    double before = c.mass();
    for (int i = 0; i < 500; i++) {
      Reef327GameTests.field(e, "age", (long) i + 20);
      if (e.scene().active()) e.scene().tick(e, 1);
      else {
        Reef327GameTests.call(
            e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
        Reef327GameTests.call(e, "steer", new Class[] {double.class}, 1);
      }
    }
    h.assertTrue(
        c.mass() < before && e.inspectFields().get("Food consumed").getAsDouble() > 0,
        "Real approach reaches a real carcass and transfers its finite tissue: "
            + e.inspectFields()
            + " position="
            + e.position()
            + " corpseBox="
            + c.getBoundingBox()
            + " scene="
            + e.scene().active());
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void opaqueWallDoesNotRevealACadaverToHagfish(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e =
        Coordinated019GameTests.expansion(
            h, a, FaunaMorph.HAGFISH, Coordinated019GameTests.center(a).add(0, .2, 0));
    var c = corpse(h, a, e.position().add(0, 0, 3));
    for (int x = -2; x <= 2; x++)
      for (int y = 0; y < 4; y++)
        h.getLevel().setBlock(a.pos.offset(x, y, 1), Blocks.STONE.defaultBlockState(), 2);
    warm(h, a, e);
    choose(h, a, e);
    h.assertTrue(
        !e.biologicalTarget().contains(c.getUUID().toString()),
        "The corpse sensor cannot see through an opaque wall");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void hungryWhaleFiltersItsMouthCellWithoutFoodInItsBodyCenterCell(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = Coordinated019GameTests.whale(h, a, Coordinated019GameTests.center(a).add(0, 1, 0));
    warm(h, a, e);
    var grid = a.grid(h.getLevel().dimension().location().toString());
    long root = grid.cellAt(e.getX(), e.getY(), e.getZ());
    var p = e.mouthPoint();
    long mouth = grid.cellAt(p.x, p.y, p.z);
    h.assertTrue(root != mouth, "Fixture crosses a real cell boundary at the mouth");
    var local = a.biology.cell(root);
    local.zoo = 0;
    var food = a.biology.cell(mouth);
    food.known = food.aquatic = food.oxygenKnown = true;
    food.zoo = 2;
    choose(h, a, e);
    h.assertTrue(
        e.biologicalAction().equals("FILTER"),
        "Scalar food at the mouth selects stationary filtering: " + e.biologicalAction());
    double before = food.zoo;
    for (int i = 0; i < 4; i++)
      Reef327GameTests.call(
          e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        food.zoo < before
            && local.zoo == 0
            && e.inspectFields().get("Food consumed").getAsDouble() > 0,
        "Mouth cell pays ingestion; no food is taken from an empty center cell");
    Reef327GameTests.done(h, a);
  }

  static void entrainment(GameTestHelper h, boolean jelly) {
    entrainment(h, jelly, 1);
  }

  static void entrainment(GameTestHelper h, boolean jelly, int rate) {
    var a = Reef327GameTests.arena(h);
    a.clock.restore(2 * rate, 0);
    var e = Coordinated019GameTests.whale(h, a, Coordinated019GameTests.center(a).add(0, 1, 0));
    Entity prey;
    if (jelly) {
      var c = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      c.setPos(e.mouthPoint().add(0, 0, .65));
      c.initialize(a, CnidarianMorph.JELLYFISH, true);
      h.getLevel().addFreshEntity(c);
      prey = c;
    } else
      prey =
          Coordinated019GameTests.expansion(
              h, a, FaunaMorph.ZOOID_KRILL, e.mouthPoint().add(0, 0, .65));
    warm(h, a, e);
    choose(h, a, e);
    h.assertTrue(
        e.biologicalAction().equals("LUNGE_FEED"),
        "Real perceived prey selects lunge feeding: " + e.biologicalAction());
    double initial = prey.position().distanceToSqr(e.mouthPoint());
    for (int i = 0; i < 180 && prey.isAlive(); i++) {
      Reef327GameTests.field(e, "age", (long) i * rate + 20);
      if (i % 20 == 0)
        Reef327GameTests.call(
            e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20. * rate);
      Reef327GameTests.call(e, "physicalSupport", new Class[] {double.class}, (double) rate);
      if (prey instanceof ForagingBody n && e.entraining(prey)) {
        var repel = (Vec3) Reef327GameTests.call(n, "separation", new Class[] {double.class}, 1.);
        h.assertTrue(repel.lengthSqr() < 1e-10, "Active ingestion cannot repel its own prey");
      }
    }
    h.assertTrue(
        !prey.isAlive() || prey.position().distanceToSqr(e.mouthPoint()) < initial,
        "The real animal is pulled toward the real mouth: "
            + e.inspectFields()
            + " phase="
            + e.feedingPhase()
            + " prey="
            + prey.position()
            + " mouth="
            + e.mouthPoint());
    h.assertTrue(
        e.inspectFields().get("Food consumed").getAsDouble() > 0 && e.metabolism.reserve > 0,
        "Actual zooid/medusa tissue reaches the whale, without forcing action or target");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void whaleActuallyEntrainsAndEatsAPerceivedZooid(GameTestHelper h) {
    entrainment(h, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void whaleActuallyEntrainsAndEatsAPerceivedMedusa(GameTestHelper h) {
    entrainment(h, true);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void poorHabitatDoesNotProhibitFiniteFoodForAHungryBenthicAnimal(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(Coordinated019GameTests.center(a));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    warm(h, a, e);
    Reef327GameTests.field(
        e,
        "habitat",
        new HabitatProfiles.Result(0, "temperature", "", Map.of("temperature", 0., "food", 1.)));
    choose(h, a, e);
    h.assertTrue(
        e.biologicalAction().equals("FORAGE"),
        "A zero suitability score is not a blanket food prohibition: " + e.biologicalAction());
    for (int i = 0; i < 5; i++)
      Reef327GameTests.call(
          e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.inspectFields().get("Food consumed").getAsDouble() > 0,
        "Finite available food is really ingested");
    Reef327GameTests.done(h, a);
  }
}
