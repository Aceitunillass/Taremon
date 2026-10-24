package com.taremon.shores.test;

import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_save6_qa")
@PrefixGameTestTemplate(false)
public final class Save6RegressionGameTests {
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void surfacingPreservesTheSelectedLateralExit(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Prerelease01GameTests.whale(h, a);
    var start = w.position();
    var selected = start.add(2, 1, 0);
    Reef327GameTests.field(w, "surface", selected);
    Reef327GameTests.field(w, "destination", selected);
    Reef327GameTests.field(w, "action", "SURFACE");
    Reef327GameTests.call(w, "steer", new Class[] {double.class}, .1);
    var destination = (Vec3) Prerelease01GameTests.get(w, "destination");
    h.assertTrue(
        destination != null
            && Math.abs(destination.x - selected.x) < 1e-8
            && Math.abs(destination.z - selected.z) < 1e-8,
        "Water in the present column must not replace the chosen lateral breathing exit: "
            + destination);
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void hungryHagfishCompletesActualCadaverFeeding(GameTestHelper h) {
    Feeding019GameTests.realSensorFindsCadaverAndHungryHagfishChoosesItOverFallbackDetritus(h);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void hungryAdultWhaleConsumesActualMouthCellFood(GameTestHelper h) {
    Feeding019GameTests.hungryWhaleFiltersItsMouthCellWithoutFoodInItsBodyCenterCell(h);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void aWallBesideANarrowHagfishDoesNotCauseSuffocation(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var morph :
        java.util.List.of(
            com.taremon.shores.fauna.FaunaMorph.HAGFISH,
            com.taremon.shores.fauna.FaunaMorph.DEEP_HAGFISH)) {
      var w =
          Coordinated019GameTests.expansion(
              h, a, morph, Coordinated019GameTests.center(a).add(0, .3, 0));
      w.setYRot(0);
      h.getLevel()
          .setBlock(
              a.pos.offset(1, 0, 0),
              net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
              2);
      h.assertTrue(
          h.getLevel().noCollision(w, w.getBoundingBox()), "Actual narrow body clears wall");
      h.assertTrue(!w.isInWall(), "Registry length is not a square suffocation box: " + morph);
      h.getLevel()
          .setBlock(
              w.blockPosition(),
              net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
              2);
      h.assertTrue(w.isInWall(), "An actual obstructed body still suffocates: " + morph);
      h.getLevel()
          .setBlock(
              w.blockPosition(),
              net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),
              2);
      w.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void hungryHagfishConsumesRealZooidTissue(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var center = Coordinated019GameTests.center(a).add(0, .4, 0);
    var hag =
        Coordinated019GameTests.expansion(
            h, a, com.taremon.shores.fauna.FaunaMorph.HAGFISH, center);
    var prey =
        Coordinated019GameTests.expansion(
            h, a, com.taremon.shores.fauna.FaunaMorph.ZOOID_KRILL, center.add(0, 0, 1));
    Feeding019GameTests.warm(h, a, hag);
    Feeding019GameTests.choose(h, a, hag);
    h.assertTrue(
        hag.biologicalAction().equals("HUNT"),
        "Real perception selects zooid prey: " + hag.biologicalDecision().debug());
    double hunger = hag.hungerScore();
    for (int n = 0; n < 120 && prey.isAlive(); n++) {
      Reef327GameTests.field(hag, "age", (long) n + 20);
      Reef327GameTests.call(
          hag, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
    }
    h.assertTrue(
        hag.inspectFields().get("Food consumed").getAsDouble() > 0 && hag.hungerScore() < hunger,
        "Zooid tissue actually pays the hagfish meal");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void whaleActuallyConsumesZooidTissue(GameTestHelper h) {
    Feeding019GameTests.entrainment(h, false);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void whaleActuallyConsumesMedusaTissue(GameTestHelper h) {
    Feeding019GameTests.entrainment(h, true);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void stationaryFilteringHasAContinuousPhysicalMouthCycle(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Prerelease01GameTests.whale(h, a);
    a.clock.restore(6, 0);
    Reef327GameTests.field(w, "action", "FILTER");
    Reef327GameTests.field(w, "actionSince", 0L);
    Reef327GameTests.field(w, "age", 10L);
    Reef327GameTests.field(w, "handling", 0.);
    h.assertTrue(
        w.oralInflowActive(),
        "Batch handling resets at 40 units must not close the physical mouth between decisions");
    Reef327GameTests.field(w, "age", 39L);
    h.assertTrue(!w.oralInflowActive(), "Mouth still closes at the end of its real feeding cycle");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void filterCommitmentIdentifiesTheFoodCellAtTheMouth(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Coordinated019GameTests.whale(h, a, Coordinated019GameTests.center(a).add(0, 1, 0));
    Feeding019GameTests.warm(h, a, w);
    var mouth = w.mouthPoint();
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(mouth.x, mouth.y, mouth.z);
    var c = a.biology.cell(key);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.zoo = 2;
    Feeding019GameTests.choose(h, a, w);
    h.assertTrue(
        w.biologicalAction().equals("FILTER") && w.biologicalTarget().equals("cell:" + key),
        "Feeding target must identify the resource actually consumed, rather than the body-centre"
            + " cell");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void whaleConsumesZooidsAtTripleAnchorSpeed(GameTestHelper h) {
    Feeding019GameTests.entrainment(h, false, 3);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void whaleConsumesMedusaeAtTripleAnchorSpeed(GameTestHelper h) {
    Feeding019GameTests.entrainment(h, true, 3);
  }
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void adultShellBuildersCanBeginWithSafeIntermediateNeeds(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var morph : java.util.List.of(
        com.taremon.shores.ecology.ShoreMorph.TURBAN_SNAIL,
        com.taremon.shores.ecology.ShoreMorph.MUREX)) {
      var c = Coordinated019GameTests.creature(h, a, morph, Coordinated019GameTests.center(a));
      c.hunger = 300;
      c.energy = 600;
      c.shelllessTicks = 0;
      var local = Reef327GameTests.cell(h, a, c);
      double minerals = local.abiotic;
      Reef327GameTests.call(c, "needs", new Class[] {});
      var shell = c.shell();
      h.assertTrue(shell != null && shell.step() > 0,
          "Shell-building adult must start before hunger 150/energy 850 or a hidden delay: " + morph);
      h.assertTrue(local.abiotic < minerals,
          "Construction must consume real local minerals: " + morph);
      h.assertTrue(c.energy < 600, "Shell growth must still cost energy");
      shell.discard(); c.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void constructionStillWaitsForFoodAndActualMinerals(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c = Coordinated019GameTests.creature(h, a,
        com.taremon.shores.ecology.ShoreMorph.TURBAN_SNAIL, Coordinated019GameTests.center(a));
    var local = Reef327GameTests.cell(h, a, c);
    c.hunger = 600; c.energy = 900; c.shelllessTicks = 0;
    Reef327GameTests.call(c, "needs", new Class[] {});
    h.assertTrue(c.shell() == null, "A hungry adult must eat before funding construction");
    c.hunger = 300; c.energy = 600; local.abiotic = 0;
    Reef327GameTests.call(c, "needs", new Class[] {});
    h.assertTrue(c.shell() == null || c.shell().step() == 0,
        "Relaxing a gate must not create shell minerals");
    Reef327GameTests.done(h, a);
  }
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void aQuarterBlockReefAttachedToAWallMustNotSuffocate(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var support = a.pos.above();
    h.getLevel().setBlock(support, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
    for (var face : net.minecraft.core.Direction.values()) {
      var reef = (com.taremon.shores.reef.ReefEchinodermEntity)
          com.taremon.shores.ShoreContent.FAUNA.get(com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
      reef.ecosystemId = a.id;
      h.assertTrue(reef.settle(h.getLevel(), support, face), "Valid surface contact: " + face);
      h.getLevel().addFreshEntity(reef);
      h.assertTrue(h.getLevel().noCollision(reef, reef.getBoundingBox()), "Actual body is clear: " + face);
      h.assertTrue(!reef.isInWall(), "A valid attachment must not use the registry placeholder as flesh: " + face);
      reef.discard();
    }
    Reef327GameTests.done(h, a);
  }
}
