package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.*;

@GameTestHolder("taremon_rest_qa")
@PrefixGameTestTemplate(false)
public final class RestUtilityGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h, boolean wet) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = -2; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -2 ? Blocks.STONE : y == -1 ? Blocks.SAND : wet ? Blocks.WATER : Blocks.AIR)
                      .defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    TerrainFixture.resume(h.getLevel(), a, 2);
    return a;
  }

  private static ArticulatedBody animal(GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m) {
    var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.genetics.set(Genome17.baseline());
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    c.hunger = 100;
    c.energy = 900;
    c.happiness = 1000;
    c.setHealth(c.getMaxHealth());
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity v) v.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 160)
  public static void restCancelsLandMoveController(GameTestHelper h) {
    rest(h, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 160)
  public static void restCancelsAquaticMoveController(GameTestHelper h) {
    rest(h, true);
  }

  private static void rest(GameTestHelper h, boolean wet) {
    var a = arena(h, wet);
    var c = animal(h, a, ShoreMorph.HERMIT_CRAB);
    c.inspectionMove(c.position().add(1.5, 0, 0));
    h.runAfterDelay(
        10,
        () -> {
          c.energy = 0;
          c.forceDecision();
        });
    Vec3[] at = {null};
    h.runAfterDelay(
        35,
        () -> {
          at[0] = c.position();
          h.assertTrue(
              (c.state().equals("REST")
                  || c.state().equals("ACTION_RECOVERY")
                  || c.state().equals("RETRACTED")
                  || c.state().equals("HOLDFAST_RETRACTED")),
              "Low energy selects genuine stopped recovery: "
                  + c.state()
                  + " "
                  + c.reason
                  + " E="
                  + c.energy
                  + " threat="
                  + c.threatScore()
                  + " "
                  + c.biologicalDecision().evaluations().stream()
                      .filter(v -> v.candidate().action().equals("REST"))
                      .map(
                          v ->
                              "score="
                                  + v.score()
                                  + " allowed="
                                  + v.candidate().allowed()
                                  + " eligible="
                                  + v.eligible()
                                  + " gate="
                                  + v.rejection())
                      .toList());
        });
    h.runAfterDelay(
        80,
        () -> {
          h.assertTrue(
              c.position().subtract(at[0]).horizontalDistance() < .08,
              "REST cannot keep old propulsion/animation target: "
                  + c.position()
                  + " "
                  + c.inspectionHistory());
          h.assertTrue(
              c.getNavigation().isDone() && !c.directPursuitActive(), "Rest has no active route");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 160)
  public static void hungryMolluskEatsSmallFinitePool(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.TURBAN_SNAIL);
    c.hunger = 950;
    c.setPos(c.getX(), c.getY() + .3, c.getZ());
    c.setNoGravity(true);
    c.setNoAi(true);
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var pool = a.biology.cell(key);
    pool.known = pool.aquatic = true;
    pool.oxygenKnown = true;
    pool.oxygen = .9;
    pool.detritus = .08;
    a.spatial(h.getLevel()).request(key);
    h.runAfterDelay(
        30,
        () -> {
          pool.known = pool.aquatic = true;
          pool.detritus = .08;
          c.forceDecision();
        });
    h.runAfterDelay(
        120,
        () -> {
          h.assertTrue(
              c.inspectionHistory().stream().anyMatch(v -> v.contains("LOCAL_MEAL")),
              "Small edible pool must permit real feeding instead of idle: "
                  + c.reason
                  + " pos="
                  + c.position()
                  + " stock="
                  + pool.detritus
                  + " "
                  + c.inspectionHistory()
                  + " "
                  + c.biologicalDecision().evaluations().stream()
                      .filter(v -> v.candidate().action().equals("FEED"))
                      .map(
                          v ->
                              v.candidate().target()
                                  + "/"
                                  + v.candidate().allowed()
                                  + "/"
                                  + v.score())
                      .toList());
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 120)
  public static void lowHappinessAloneCannotSelectHealthRecovery(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.HERMIT_CRAB);
    c.happiness = 0;
    c.forceDecision();
    h.runAfterDelay(
        60,
        () -> {
          h.assertTrue(
              !c.biologicalIntent().equals("RECOVER"),
              "Low happiness cannot demand health recovery at full HP");
          for (var row : c.biologicalDecision().evaluations())
            if (row.candidate().action().equals("RECOVER"))
              h.assertTrue(row.candidate().urgency() == 0, "Recovery represents actual HP deficit");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 120)
  public static void healthyGullPreensWithoutIdleFlight(GameTestHelper h) {
    var a = arena(h, false);
    var g = ShoreContent.GULL.get().create(h.getLevel());
    g.ecosystemId = a.id;
    g.genetics.set(Genome17.baseline());
    g.hunger = 100;
    g.energy = 950;
    g.happiness = 700;
    g.setNoAi(true);
    g.setHealth(g.getMaxHealth());
    g.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(g);
    a.participants.register(g);
    h.runAfterDelay(
        80,
        () -> {
          h.assertTrue(
              g.inspectionHistory().stream()
                  .anyMatch(v -> v.contains("PREEN") || v.contains("TAKEOFF")),
              "Satisfied supported gull performs feather maintenance or purposeful exploration: "
                  + g.inspectionHistory()
                  + " ");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 100)
  public static void eyesightRejectsRearAndSolidWall(GameTestHelper h) {
    var a = arena(h, false);
    var observer = animal(h, a, ShoreMorph.HERMIT_CRAB);
    var target = animal(h, a, ShoreMorph.HERMIT_CRAB);
    observer.setNoAi(true);
    target.setNoAi(true);
    observer.setYRot(0);
    observer.setXRot(0);
    observer.yHeadRot = 0;
    target.setPos(observer.getX(), observer.getY(), observer.getZ() + 3);
    h.assertTrue(
        com.taremon.shores.biology.AnimalPerception.sees(observer, target, 8),
        "Front target visible");
    target.setPos(observer.getX(), observer.getY(), observer.getZ() - 3);
    h.assertTrue(
        !com.taremon.shores.biology.AnimalPerception.sees(observer, target, 8),
        "Rear target excluded");
    target.setPos(observer.getX(), observer.getY(), observer.getZ() + 3);
    a.simulationRate(0);
    for (int y = 0; y <= 2; y++)
      h.getLevel()
          .setBlock(observer.blockPosition().offset(0, y, 1), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        !com.taremon.shores.biology.AnimalPerception.sees(observer, target, 8),
        "Opaque wall blocks visual discovery");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 100)
  public static void wellbeingSurvivesEntitySaveAndDoesNotCompound(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.HERMIT_CRAB);
    c.happiness = 500;
    c.wellbeingEvent(30);
    h.assertTrue(c.happiness == 530, "Completed event creates modest happiness");
    var tag = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    copy.load(tag);
    h.assertTrue(
        copy.happiness == 530
            && copy.saveWithoutId(new net.minecraft.nbt.CompoundTag())
                .contains("WellbeingProgress"),
        "New fractional wellbeing state and happiness persist");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 120)
  public static void shellSleepPersistsWithClosedValvesAndNoPropulsion(GameTestHelper h) {
    var a = arena(h, true);
    var animals = new ArrayList<ArticulatedBody>();
    for (var morph :
        List.of(
            ShoreMorph.HERMIT_CRAB,
            ShoreMorph.CLAM,
            ShoreMorph.MUSSEL,
            ShoreMorph.OYSTER,
            ShoreMorph.MUREX,
            ShoreMorph.TURBAN_SNAIL)) {
      var c = animal(h, a, morph);
      c.setNoAi(true);
      c.debugCreateShell();
      if (c.shell() == null) {
        var shell = ShoreContent.SHELL.get().create(h.getLevel());
        shell.kind("mollusk_shell");
        shell.step(shell.total());
        shell.setPos(c.position());
        h.getLevel().addFreshEntity(shell);
        shell.attach(c);
      }
      c.energy = 0;
      c.restInShelter();
      animals.add(c);
    }
    h.onEachTick(
        () -> {
          for (var c : animals) {
            c.energy = 0;
            c.restInShelter();
          }
        });
    h.runAfterDelay(
        30,
        () -> {
          for (var c : animals) {
            h.assertTrue(
                c.state().equals("RETRACTED") || c.state().equals("HOLDFAST_RETRACTED"),
                "Shell sleep reaches and retains final sheltered pose: "
                    + c.morph()
                    + " "
                    + c.state());
            c.restInShelter();
            h.assertTrue(
                !c.getNavigation().isInProgress() && !c.directPursuitActive(),
                "Sleep cancels all movement");
            if (c.morph().bivalve())
              h.assertTrue(
                  BivalveBehavior.opening("clam_shell", c.state(), true, 100) == 0,
                  "Valves remain closed even with gape flag");
          }
          done(h, a);
        });
  }
}
