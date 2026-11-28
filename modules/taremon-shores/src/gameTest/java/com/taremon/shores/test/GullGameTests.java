package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class GullGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -1; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z), (y == -1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent loaded dry nesting arena");
    a.simulationRate(0);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.resume(h.getLevel(), a, 2);
    return a;
  }

  private static FlightBody gull(GameTestHelper h, EcosystemData.Anchor a, String sex) {
    var g = ShoreContent.GULL.get().create(h.getLevel());
    g.ecosystemId = a.id;
    g.genetics.set(Genome17.baseline());
    var role = new CompoundTag();
    role.putString("Sex", sex);
    g.life.load(role);
    g.age = 3000;
    g.hunger = 100;
    g.energy = 1000;
    g.metabolism.reserve = 3;
    g.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    g.setNoAi(true);
    h.getLevel().addFreshEntity(g);
    a.participants.register(g);
    return g;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity entity) entity.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 240)
  public static void pregnantMotherFindsSupportFromElevatedAirColumn(GameTestHelper h) {
    var a = arena(h);
    var mother = gull(h, a, "FEMALE");
    mother.setNoAi(false);
    mother.setPos(a.pos.getX() + .5, a.pos.getY() + 4, a.pos.getZ() + .5);
    mother.metabolism.reserve -= 1;
    mother.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
    mother.reproduction.reservedMass = 1;
    mother.reproduction.gestation = 600;
    h.runAfterDelay(
        200,
        () -> {
          h.assertTrue(
              mother.nestId != null,
              "Bounded downward scan cannot skip support due to altitude/parity: "
                  + mother.position()
                  + " "
                  + mother.inspectionHistory());
          h.assertTrue(
              h.getLevel().getEntity(mother.nestId) instanceof GullNestEntity,
              "Elevated mother lays a real supported nest");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 160)
  public static void adultEmergesFromWaterAndCannotPursueDeepSubmergedPrey(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(0);
    for (int x = 0; x <= 2; x++)
      for (int z = 0; z <= 2; z++)
        for (int y = 0; y <= 2; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    TerrainFixture.resume(h.getLevel(), a, 2);
    var bird = gull(h, a, "MALE");
    bird.setNoAi(false);
    bird.hunger = 900;
    bird.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
    var prey = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    prey.ecosystemId = a.id;
    prey.setPos(a.pos.getX() + 1.5, a.pos.getY(), a.pos.getZ() + 1.5);
    prey.debugPause();
    h.getLevel().addFreshEntity(prey);
    float health = prey.getHealth();
    h.runAfterDelay(
        130,
        () -> {
          h.assertTrue(
              !bird.isInWater(),
              "Accidental immersion must physically emerge: "
                  + bird.position()
                  + " "
                  + bird.inspectionHistory());
          h.assertTrue(
              bird.inspectionHistory().stream().anyMatch(e -> e.contains("ESCAPE_WATER")),
              "Water has a real escape state");
          h.assertTrue(
              prey.getHealth() == health && prey.getVehicle() == null,
              "Deep underwater prey cannot be attacked/carried from air");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 160)
  public static void dryFlightDetoursAroundActualSolidObstacle(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(0);
    var bird = gull(h, a, "MALE");
    bird.setNoAi(false);
    bird.setPos(a.pos.getX() - 2, a.pos.getY() + 1, a.pos.getZ() + .5);
    for (int y = 0; y <= 3; y++)
      for (int z = -1; z <= 1; z++)
        h.getLevel().setBlock(a.pos.offset(0, y, z), Blocks.STONE.defaultBlockState(), 2);
    TerrainFixture.resume(h.getLevel(), a, 2);
    var corpse = ShoreContent.CARCASS.get().create(h.getLevel());
    corpse.initialize(a.id, UUID.randomUUID(), ShoreMorph.TURBAN_SNAIL, 1);
    corpse.setPos(a.pos.getX() + 2, a.pos.getY(), a.pos.getZ() + .5);
    corpse.setNoGravity(true);
    h.getLevel().addFreshEntity(corpse);
    bird.hunger = 900;
    bird.preyId = corpse.getUUID();
    var start = bird.position();
    h.assertTrue(
        !com.taremon.shores.biology.AnimalPerception.sees(bird, corpse, 24),
        "Wall hides the prey even if an old/debug target UUID remains");
    h.runAfterDelay(
        130,
        () -> {
          h.assertTrue(!bird.isInWater(), "Search remains dry");
          h.assertTrue(
              bird.position().distanceToSqr(start) > 1,
              "Blind animal searches physically rather than hovering at the wall");
          h.assertTrue(
              h.getLevel().noCollision(bird, bird.getBoundingBox()),
              "Search never crosses solid collision geometry");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1100)
  public static void realContactCourtshipPaysOneOrTwoPersistentEggs(GameTestHelper h) {
    var a = arena(h);
    GullCourtFixture.food(h, a);
    var mother = gull(h, a, "FEMALE");
    var father = gull(h, a, "MALE");
    a.simulationRate(0);
    h.startSequence().thenWaitUntil(() -> h.assertTrue(
        h.getLevel().getEntity(mother.getUUID()) == mother
            && h.getLevel().getEntity(father.getUUID()) == father,
        "Court participants are published before the initial habitat capture"))
        .thenExecute(() -> {
          GullCourtFixture.observe(h, a, father, mother);
          TerrainFixture.resume(h.getLevel(), a, 2);
        });
    // Keep the failure-book message bounded and emit the complete diagnostic once near timeout.
    h.runAfterDelay(1090, () -> {
      if (mother.nestId == null) {
        System.err.println("COURTSHIP_NEST_QA " + mother.inspectionHistory()
            + " decision=" + mother.biologicalDecision().debug());
      }
    });
    h.startSequence().thenWaitUntil(() -> h.assertTrue(
        mother.nestId != null,
        "Physical courtship and internal gestation produce nest; see COURTSHIP_NEST_QA in server log"))
        .thenExecute(() -> {
          var entity = h.getLevel().getEntity(mother.nestId);
          h.assertTrue(entity instanceof GullNestEntity, "One persistent nest object");
          var nest = (GullNestEntity) entity;
          h.assertTrue(
              nest.brood.eggs >= 1 && nest.brood.eggs <= 2 && nest.brood.mass == 1,
              "Exactly 1–2 eggs consume the one paid biparental mass reserve");
          h.assertTrue(
              mother.reproduction.reservedMass == 0 && father.nestId.equals(mother.nestId),
              "Both parents reference the same independently persistent brood");
          var saved = nest.saveWithoutId(new CompoundTag());
          var copy = ShoreContent.GULL_NEST.get().create(h.getLevel());
          copy.load(saved);
          h.assertTrue(
              copy.brood.id.equals(nest.brood.id)
                  && copy.brood.maternal.equals(mother.genetics.genome()),
              "Brood identity and parental genome survive actual entity save/load");
          copy.discard();
          father.discard();
          h.assertTrue(!nest.isRemoved(), "Father loss does not delete eggs");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 2750)
  public static void survivingParentIncubatesTwoDistinctGroundBoundChicks(GameTestHelper h) {
    var a = arena(h);
    var mother = gull(h, a, "FEMALE");
    var father = gull(h, a, "MALE");
    var brood =
        new GullBrood(
            UUID.randomUUID(),
            mother.getUUID(),
            father.getUUID(),
            mother.genetics.genome(),
            father.genetics.genome(),
            2,
            1);
    var nest = ShoreContent.GULL_NEST.get().create(h.getLevel());
    nest.initialize(a, brood);
    nest.setPos(mother.position());
    h.getLevel().addFreshEntity(nest);
    mother.nestId = father.nestId = nest.getUUID();
    mother.cooldown = 100000;
    father.discard();
    h.runAfterDelay(
        2650,
        () -> {
          h.assertTrue(
              brood.hatched == 2
                  && brood.children.size() == 2
                  && !brood.children.get(0).equals(brood.children.get(1)),
              "Surviving mother actually incubates and hatches both eggs once: "
                  + mother.inspectionHistory()
                  + " incubation="
                  + brood.incubation);
          for (var id : brood.children) {
            var chick = (FlightBody) h.getLevel().getEntity(id);
            h.assertTrue(
                chick != null && chick.baby() && !chick.flying(),
                "Hatched chick is a distinct ground-bound life stage");
            h.assertTrue(
                !chick.life.reproductive(0, 1, 1, 0, true),
                "Baby cannot reproduce regardless of favorable stats");
            h.assertTrue(
                chick
                    .genetics
                    .genome()
                    .equals(
                        Genome17.sexual(
                            brood.maternal,
                            brood.paternal,
                            new Random(
                                brood.id.getLeastSignificantBits()
                                    ^ brood.children.indexOf(id) * 0x9e3779b97f4a7c15L))),
                "Genome is inherited at each actual hatching");
          }
          h.assertTrue(brood.mass == 0, "Finite egg reserve is fully transferred once");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 40)
  public static void gullPauseAndRespirationDoNotConsumeAquaticOxygen(GameTestHelper h) {
    var a = arena(h);
    var g = gull(h, a, "MALE");
    a.simulationRate(0);
    var cell = a.biology.cell(0);
    cell.oxygen = .63;
    cell.oxygenKnown = true;
    long age = g.age;
    double reserve = g.metabolism.reserve;
    h.runAfterDelay(
        25,
        () -> {
          h.assertTrue(
              g.age == age && g.metabolism.reserve == reserve && cell.oxygen == .63,
              "Pause freezes gull progression and oxygen");
          var saved = g.saveWithoutId(new CompoundTag());
          g.tick();
          h.assertTrue(
              g.age == age && cell.oxygen == .63,
              "Gull tick cannot create a submerged respiratory sink");
          var copy = ShoreContent.GULL.get().create(h.getLevel());
          copy.load(saved);
          h.assertTrue(
              copy.genetics.genome().equals(g.genetics.genome()) && copy.age == age,
              "Genome and simulation age survive reload");
          copy.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1000)
  public static void actualBeakCarryAndGravityFractureTheSharedShell(GameTestHelper h) {
    var a = arena(h);
    var bird = gull(h, a, "MALE");
    bird.hunger = 900;
    var prey = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    prey.genetics.set(Genome17.baseline());
    prey.ecosystemId = a.id;
    prey.born(Genome17.baseline(), null, .6);
    prey.setPos(bird.getX() + .4, bird.getY(), bird.getZ());
    h.getLevel().addFreshEntity(prey);
    EcosystemData.get(h.getLevel()).register(prey);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    shell.kind("baby_mollusk_shell");
    shell.step(shell.total());
    shell.setPos(prey.position());
    h.getLevel().addFreshEntity(shell);
    shell.attach(prey);
    h.assertTrue(prey.shell() == shell, "Prey owns its real shell");
    h.runAfterDelay(
        60,
        () -> {
          try {
            java.nio.file.Files.writeString(
                java.nio.file.Path.of("gull-carry-decision.json"), bird.inspection().toString());
          } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
          }
        });
    int original = shell.voxels.presentCount(shell.step());
    a.biology.cell(0).phyto = 1000;
    final double[] maxFall = {0}, maxY = {prey.getY()};
    h.onEachTick(
        () -> {
          maxFall[0] = Math.max(maxFall[0], prey.fallDistance);
          maxY[0] = Math.max(maxY[0], prey.getY());
        });
    h.runAfterDelay(
        900,
        () -> {
          var events = bird.inspectionHistory();
          h.assertTrue(
              events.stream().anyMatch(s -> s.contains("GRAB"))
                  && events.stream().anyMatch(s -> s.contains("CLIMB_DROP"))
                  && events.stream().anyMatch(s -> s.contains("DROP |")),
              "Real predator reaches, grasps, climbs and releases: " + events);
          h.assertTrue(
              shell.voxels.presentCount(shell.step()) < original,
              "Ordinary falling fractures shared shell voxels; maxFall="
                  + maxFall[0]
                  + " height="
                  + (maxY[0] - a.pos.getY())
                  + " prey="
                  + prey.position()
                  + " bird="
                  + bird.position()
                  + " history="
                  + events
                  + " preyHistory="
                  + prey.inspectionHistory());
          h.assertTrue(
              prey.inspectionHistory().stream().anyMatch(s -> s.contains("DIED fall"))
                  || prey.getHealth() < prey.getMaxHealth(),
              "Normal living fall damage reaches the physical prey");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 240)
  public static void capturesMovingShelledPreyWithoutHovering(GameTestHelper h) {
    movingPrey(h, true, false);
  }

  @GameTest(template = "empty", timeoutTicks = 240)
  public static void catchesMovingUnshelledPreyWithoutHovering(GameTestHelper h) {
    movingPrey(h, false, false);
  }

  @GameTest(template = "empty", timeoutTicks = 240)
  public static void capturesMovingSurfacePreyWithoutEnteringWater(GameTestHelper h) {
    movingPrey(h, true, true);
  }

  private static void movingPrey(GameTestHelper h, boolean shelled, boolean wet) {
    var a = arena(h);
    a.simulationRate(0);
    for (int x = -14; x <= 14; x++)
      for (int z = -5; z <= 5; z++)
        h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
    if (wet)
      for (int x = -14; x <= 14; x++)
        for (int z = -2; z <= 2; z++)
          h.getLevel().setBlock(a.pos.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
    TerrainFixture.resume(h.getLevel(), a, 1);
    var bird = gull(h, a, "MALE");
    bird.setHealth(bird.getMaxHealth());
    bird.setNoAi(false);
    bird.hunger = 950;
    bird.setYRot(-90);
    bird.yHeadRot = -90;
    bird.setPos(a.pos.getX() - 7, a.pos.getY() + 3, a.pos.getZ() + .5);
    var prey =
        ShoreContent.CREATURES
            .get(shelled ? ShoreMorph.HERMIT_CRAB : ShoreMorph.CHONKY_SHRIMP)
            .get()
            .create(h.getLevel());
    prey.ecosystemId = a.id;
    prey.genetics.set(Genome17.baseline());
    prey.born(Genome17.baseline(), null, .6);
    prey.setPos(a.pos.getX(), a.pos.getY() + (wet ? .5 : 0), a.pos.getZ() + .5);
    prey.setNoGravity(wet);
    prey.setHealth(prey.getMaxHealth());
    prey.setNoAi(true);
    prey.debugPause();
    h.getLevel().addFreshEntity(prey);
    a.participants.register(prey);
    if (shelled) {
      var shell = ShoreContent.SHELL.get().create(h.getLevel());
      shell.kind("baby_mollusk_shell");
      shell.step(shell.total());
      shell.setPos(prey.position());
      h.getLevel().addFreshEntity(shell);
      shell.attach(prey);
    }
    float health = prey.getHealth();
    boolean[] captured = {false};
    double[] maxY = {bird.getY()};
    int[] sample = {0};
    h.onEachTick(
        () -> {
          if (++sample[0] % 20 == 0 && !captured[0])
            System.out.println(
                "PURSUIT_QA shelled="
                    + shelled
                    + " wet="
                    + wet
                    + " tick="
                    + sample[0]
                    + " bird="
                    + bird.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(a.pos))
                    + " prey="
                    + prey.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(a.pos))
                    + " delta="
                    + bird.getDeltaMovement()
                    + " "
                    + bird.movementDiagnostics());
          maxY[0] = Math.max(maxY[0], bird.getY());
          if (prey.getVehicle() == bird || prey.getHealth() < health) captured[0] = true;
          if (!captured[0] && !prey.isRemoved()) {
            prey.setDeltaMovement(.04 * a.clock.delta(), 0, 0);
            prey.move(
                net.minecraft.world.entity.MoverType.SELF,
                new net.minecraft.world.phys.Vec3(.04 * a.clock.delta(), 0, 0));
          }
        });
    h.runAfterDelay(
        210,
        () -> {
          h.assertTrue(
              captured[0],
              "Physical intercept of moving "
                  + (shelled ? "shelled" : "unshelled")
                  + " prey: "
                  + bird.position()
                  + " prey="
                  + prey.position()
                  + " "
                  + bird.inspectionHistory());
          if (wet) h.assertTrue(!bird.isInWater(), "Surface hunting keeps gull body out of water");
          h.assertTrue(
              maxY[0] <= a.pos.getY() + 10,
              "Purposeful hunt/drop stays near ground, never ecosystem ceiling");
          h.assertTrue(
              bird.biologicalDecision().evaluations().stream()
                  .noneMatch(
                      e ->
                          Set.of("SHORT_FLIGHT", "PATROL", "WALK")
                              .contains(e.candidate().action())),
              "Flight/walk completion is not a Utility motive");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 340)
  public static void elevatedLegacyGullReturnsToGroundInsteadOfCeiling(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(1);
    var bird = gull(h, a, "MALE");
    bird.setHealth(bird.getMaxHealth());
    bird.setNoAi(false);
    bird.setPos(a.pos.getX() + .5, a.pos.getY() + 20, a.pos.getZ() + .5);
    double[] top = {bird.getY()};
    h.onEachTick(() -> top[0] = Math.max(top[0], bird.getY()));
    h.runAfterDelay(
        300,
        () -> {
          h.assertTrue(top[0] <= a.pos.getY() + 20.1, "No ratcheting upward without support");
          h.assertTrue(
              bird.getY() < a.pos.getY() + 5,
              "Existing elevated gull finds loaded support below and returns: "
                  + bird.position()
                  + " "
                  + bird.inspectionHistory());
          done(h, a);
        });
  }
}
