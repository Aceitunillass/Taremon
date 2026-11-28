package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class D23ArchitectureGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h, boolean wet) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -7; x <= 7; x++)
      for (int z = -7; z <= 7; z++)
        for (int y = -3; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -3 ? Blocks.STONE : y < 0 ? Blocks.SAND : wet ? Blocks.WATER : Blocks.AIR)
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
    h.getLevel().addFreshEntity(c);
    EcosystemData.get(h.getLevel()).register(c);
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    for (var c : List.copyOf(a.members)) if (c.shell() != null) c.shell().discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static void mature(GameTestHelper h, ShoreMorph m) {
    var a = arena(h, true);
    var c = animal(h, a, m);
    var genome = Genome17.baseline().with(Genome17.Locus.PHENOTYPIC_VARIANT, 2);
    c.born(genome, UUID.randomUUID(), 1);
    c.hunger = 0;
    c.energy = 1000;
    c.happiness = 1000;
    c.setHealth(c.getMaxHealth());
    c.lifeHistory.ingest(8);
    c.debugCreateShell();
    var shell = c.shell();
    shell.step(shell.total());
    shell.removeFragment(0);
    if (shell.total() > 2) shell.replaceFragment(2);
    var id = shell.getUUID();
    var kind = shell.kind();
    var at = shell.position();
    c.lifeHistory.advance(
        100000,
        100000,
        0,
        1,
        1,
        0,
        c.genetics.profile(),
        AnimalLifeProfiles.of(m).maturation(),
        () -> false);
    h.assertTrue(
        c.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY,
        "Resolved physical transaction must precede ADULT");
    c.load(c.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        c.shellId.equals(id) && !c.maturationCommitted(),
        "Reload before maturation retains pending attachment and cannot duplicate transition");
    h.runAfterDelay(
        8,
        () -> {
          h.assertTrue(
              c.lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT && c.maturationCommitted(),
              "Maturation committed once");
          h.assertTrue(
              id.equals(c.abandonedBabyShell()) && shell.owner == null,
              "Same abandoned identity clears ownership");
          h.assertTrue(
              !shell.isRemoved() && kind.equals(shell.kind()),
              "Baby shell persists with original geometry");
          h.assertTrue(
              !shell.fragmentPresent(0) && shell.voxels.living(2, shell.step()),
              "Drilling and sponge replacement survive abandonment");
          h.assertTrue(
              c.genetics.genome().equals(genome) && shell.phenotype().equals("C"),
              "Organism genotype and juvenile phenotype retained");
          h.assertTrue(shell.position().distanceTo(at) < 1, "No maturation teleport");
          c.debugCreateShell();
          var adult = c.shell();
          h.assertTrue(
              adult != null && !adult.getUUID().equals(id) && !adult.kind().startsWith("baby_"),
              "Adult builds distinct identity and adult geometry");
          h.assertTrue(adult.step() == 0, "Adult construction starts empty");
          var restored = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
          restored.load(c.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              restored.maturationCommitted()
                  && id.equals(restored.abandonedBabyShell())
                  && restored.shellId.equals(adult.getUUID()),
              "Save after maturation cannot replay or lose either shell");
          restored.discard();
          adult.discard();
          shell.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void molluskMaturationPreservesOldShellAndBuildsDistinctAdult(GameTestHelper h) {
    mature(h, ShoreMorph.TURBAN_SNAIL);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void murexMaturationPreservesDamageSpongePhenotypeAndIdentity(GameTestHelper h) {
    mature(h, ShoreMorph.MUREX);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void unresolvedBabyShellDefersMaturationAndKeepsReference(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.TURBAN_SNAIL);
    c.born(Genome17.baseline(), null, 1);
    c.hunger = 0;
    c.energy = 1000;
    c.setHealth(c.getMaxHealth());
    c.lifeHistory.ingest(8);
    c.lifeHistory.advance(100000, 100000, 0, 1, 1, 0, c.genetics.profile(), 24000, () -> false);
    UUID unloaded = UUID.randomUUID();
    c.shellId = unloaded;
    h.runAfterDelay(
        8,
        () -> {
          h.assertTrue(
              c.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
                  && c.shellId.equals(unloaded),
              "Unloaded shell cannot be erased or adult stage committed");
          var copy = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
          copy.load(c.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              copy.shellId.equals(unloaded)
                  && copy.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
                  && !copy.maturationCommitted(),
              "Pending transaction survives save/load");
          copy.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void gullPerchSearchUsesFullSixBlockRadius(GameTestHelper h) {
    var a = arena(h, false);
    a.simulationRate(0);
    for (int x = -7; x <= 7; x++)
      for (int z = -7; z <= 7; z++)
        for (int y = -3; y < 0; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
    h.getLevel().setBlock(a.pos.offset(6, -1, 0), Blocks.STONE.defaultBlockState(), 2);
    TerrainFixture.resume(h.getLevel(), a, 2);
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id;
    gull.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(gull);
    var found = gull.debugFindDrySupport(h.getLevel(), a, 6);
    h.assertTrue(
        found != null && found.getX() == a.pos.getX() + 6,
        "Requested radius includes six blocks, not a cap of two");
    gull.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void healthyDryGullChoosesObservableAmbientAction(GameTestHelper h) {
    var a = arena(h, false);
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id;
    gull.genetics.set(Genome17.baseline());
    gull.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    gull.hunger = 100;
    gull.energy = 950;
    gull.setHealth(gull.getMaxHealth());
    h.getLevel().addFreshEntity(gull);
    a.participants.register(gull);
    h.runAfterDelay(
        80,
        () -> {
          h.assertTrue(
              gull.biologicalDecision().evaluations().stream()
                  .noneMatch(
                      e ->
                          Set.of("SHORT_FLIGHT", "PATROL", "WALK")
                              .contains(e.candidate().action())),
              "Healthy gull has no purposeless locomotion motives");
          h.assertTrue(
              gull.inspectionHistory().stream()
                  .anyMatch(
                      s ->
                          s.contains("PREEN")
                              || s.contains("REST")
                              || s.contains("LANDING")
                              || s.contains("Explore an unknown local habitat")),
              "Satisfied gull maintains feathers, rests when needed or explores local habitat");
          h.assertTrue(
              !gull.biologicalDecision().evaluations().isEmpty()
                  && gull.biologicalDecision().evaluations().size() <= 24,
              "All generated concrete opportunities share one bounded candidate trace");
          done(h, a);
        });
  }

  @GameTest(batch = "burial_regression", template = "empty", timeoutTicks = 240)
  public static void clamRemainsFullyBuriedThroughFilteringRestAndPause(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.CLAM);
    c.hunger = 100;
    c.energy = 900;
    c.happiness = 800;
    c.debugCreateShell();
    c.shell().step(c.shell().total());
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var cell = a.biology.cell(key);
    cell.phyto = cell.detritus = cell.abiotic = 100;
    cell.oxygen = .9;
    cell.oxygenKnown = true;
    c.setState("BURIED_FILTERING", "filter_cirri", "Burial regression fixture");
    double y = c.getY();
    h.runAfterDelay(
        100,
        () -> {
          h.assertTrue(
              c.burial() >= .99,
              "Filtering hides full shell, not only 60 percent: state="
                  + c.state()
                  + " burial="
                  + c.burial()
                  + " grounded="
                  + c.onGround()
                  + " moisture="
                  + c.environmentMoisture()
                  + " y="
                  + c.getY()
                  + " reason="
                  + c.reason);
          h.assertTrue(
              Math.abs(c.getY() - y) < .15, "Supported body does not bounce up while buried");
          c.energy = 100;
        });
    h.runAfterDelay(
        140,
        () -> {
          h.assertTrue(
              c.burial() >= .99 && c.state().equals("BURIED_REST"),
              "Recovery retains hidden body and retracted cirri: state="
                  + c.state()
                  + " burial="
                  + c.burial()
                  + " energy="
                  + c.energy
                  + " y="
                  + c.getY()
                  + " moisture="
                  + c.environmentMoisture()
                  + " reason="
                  + c.reason);
          a.simulationRate(0);
        });
    h.runAfterDelay(
        180,
        () -> {
          h.assertTrue(
              c.burial() >= .99 && Math.abs(c.getY() - y) < .15,
              "Pause preserves supported burial pose");
          c.shell().discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 180)
  public static void propaguleColonizesRealAbandonedBabyShell(GameTestHelper h) {
    var a = arena(h, true);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    shell.kind("baby_murex_shell");
    shell.step(shell.total());
    shell.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(shell);
    UUID id = shell.getUUID();
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(shell.position());
    sponge.initializeManual(a);
    sponge.cycle.newborn(.3);
    h.getLevel().addFreshEntity(sponge);
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(sponge.getX(), sponge.getY(), sponge.getZ());
    var cell = a.biology.cell(key);
    cell.phyto = cell.detritus = cell.abiotic = 100;
    cell.oxygen = .9;
    cell.oxygenKnown = cell.known = cell.aquatic = true;
    h.runAfterDelay(
        120,
        () -> {
          h.assertTrue(
              sponge.cycle.host != null && sponge.cycle.host.equals(id),
              "Empty abandoned juvenile shell is a real eligible host");
          h.assertTrue(
              shell.owner == null
                  && shell.getUUID().equals(id)
                  && shell.kind().equals("baby_murex_shell"),
              "Colonization preserves empty ownership and juvenile identity");
          h.assertTrue(
              shell.voxels.tissue(shell.step()) > 0,
              "Conversion uses real baby microvoxels, not fake food");
          sponge.discard();
          shell.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void psychologyIsOptionalAndOnlyWritesActualExperience(GameTestHelper h) {
    UUID id = UUID.randomUUID();
    var tag = new CompoundTag();
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(id, tag);
    h.assertTrue(!tag.contains("Psychology"), "No invented memory before experience");
    com.taremon.anchorlib.biology.extension.BiologyExtensions.event(
        id,
        new com.taremon.anchorlib.biology.extension.BiologyExtensions.Event("FEED", "", .7, 10));
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(id, tag);
    boolean active = net.neoforged.fml.ModList.get().isLoaded("anchorlib_psychology");
    h.assertTrue(
        tag.contains("Psychology") == active,
        "Absent addon writes nothing; present addon saves observed experience");
    var inspect = new com.google.gson.JsonObject();
    com.taremon.anchorlib.biology.extension.BiologyExtensions.inspect(id, 10, inspect);
    h.assertTrue(
        inspect.has("Psychology") == active,
        "Optional UI provider exists only with real data and addon");
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(id);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void realSurfacePreyAccessibleButDeepPreyExcluded(GameTestHelper h) {
    var a = arena(h, true);
    var bird = ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId = a.id;
    bird.setPos(a.pos.getX() + 2.5, a.pos.getY() + 5, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(bird);
    var prey = animal(h, a, ShoreMorph.CLAM);
    prey.born(Genome17.baseline(), null, .2);
    prey.setPos(a.pos.getX() + .5, a.pos.getY() + 3.6, a.pos.getZ() + .5);
    h.assertTrue(
        bird.surfacePrey(prey),
        "Physical shallow surface prey has a loaded collision-free air approach");
    prey.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
    h.assertTrue(
        !bird.surfacePrey(prey), "Deep water cannot become accessible food from an aerial route");
    bird.discard();
    done(h, a);
  }

  @GameTest(batch = "d23_hotfix", template = "empty", timeoutTicks = 20)
  public static void hiddenFilteringClamImmediatelyCancelsMurexDrilling(GameTestHelper h) {
    var a = arena(h, true);
    var prey = animal(h, a, ShoreMorph.CLAM);
    prey.debugCreateShell();
    prey.shell().step(prey.shell().total());
    prey.debugPaused = true;
    prey.setState("BURIED_FILTERING", "filter_cirri", "Hidden from first tick");
    var hunter = animal(h, a, ShoreMorph.MUREX);
    hunter.hunger = 900;
    hunter.energy = 900;
    hunter.targetId = prey.getUUID();
    hunter.setState("DRILLING", "drill", "Previously acquired prey");
    int shellCount = prey.shell().step();
    float health = prey.getHealth();
    h.runAfterDelay(
        3,
        () -> {
          h.assertTrue(
              hunter.targetId == null
                  && !hunter.state().equals("DRILLING")
                  && !hunter.state().equals("FEED"),
              "Buried prey releases drilling/feeding target immediately");
          h.assertTrue(
              prey.getHealth() == health && prey.shell().step() == shellCount,
              "No hidden prey tissue or shell damage");
          prey.shell().discard();
          done(h, a);
        });
  }

  @GameTest(batch = "d23_hotfix", template = "empty", timeoutTicks = 20)
  public static void clamLaysOnPhysicalFloorAcrossCellBoundary(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.CLAM);
    c.hunger = 100;
    c.energy = 900;
    c.age = 3000;
    c.reproduction.reservedMass = 1;
    c.reproduction.fertilize(Genome17.baseline(), null, false);
    c.reproduction.gestation = 700;
    var support =
        com.taremon.shores.biology.AnimalReproductionController.localLaySupport(c, a, h.getLevel());
    h.assertTrue(
        support != null && support.face() == net.minecraft.core.Direction.UP.ordinal(),
        "Actual floor under feet is eligible independently of cached cell supports");
    h.assertTrue(
        com.taremon.shores.biology.AnimalReproductionController.decide(c, a)
            && c.state().equals("LAY_BROOD")
            && !c.reproduction.fertilized,
        "Paid brood is deposited without circling a wall or repeated LAY_APPROACH");
    done(h, a);
  }

  @GameTest(batch = "d23_hotfix", template = "empty", timeoutTicks = 180)
  public static void gullSurveyContinuesBeyondTwoSecondsAndReloadsRoute(GameTestHelper h) {
    var a = arena(h, false);
    var bird = ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId = a.id;
    bird.genetics.set(Genome17.baseline());
    bird.hunger = 900;
    bird.energy = 950;
    bird.setHealth(bird.getMaxHealth());
    bird.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(bird);
    bird.debugStartSurvey(a);
    h.assertTrue(
        bird.inspection().get("waypointsRemaining").getAsInt() > 1,
        "Survey has multiple loaded physical waypoints");
    var saved = bird.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.GULL.get().create(h.getLevel());
    copy.load(saved);
    h.assertTrue(
        copy.inspection().get("waypointsRemaining").getAsInt()
            == bird.inspection().get("waypointsRemaining").getAsInt(),
        "Save/load retains actual route");
    copy.discard();
    h.runAfterDelay(
        60,
        () -> {
          var inspection = bird.inspection();
          boolean persists = bird.flying() && inspection.get("waypointsRemaining").getAsInt() > 0;
          if (!persists) {
            // Full Inspector JSON exceeds the vanilla GameTest failure-book page limit.
            System.err.println("SURVEY_PERSIST_QA " + inspection);
          }
          h.assertTrue(persists,
              "Cooldown cannot replace the flight with REST after one or two seconds; "
                  + "see SURVEY_PERSIST_QA in server log");
        });
    h.runAfterDelay(
        140,
        () -> {
          h.assertTrue(
              bird.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(a.pos)) > 1,
              "Gull actually moves through the physical route");
          bird.discard();
          done(h, a);
        });
  }

  @GameTest(batch = "d23_hotfix", template = "empty", timeoutTicks = 20)
  public static void gullPreyAccessHonorsThreeQuarterBlockLimit(GameTestHelper h) {
    var a = arena(h, true);
    var bird = ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId = a.id;
    bird.setPos(a.pos.getX() + .5, a.pos.getY() + 5, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(bird);
    var prey = animal(h, a, ShoreMorph.CHONKY_SHRIMP);
    prey.born(Genome17.baseline(), null, .2);
    prey.setPos(a.pos.getX() + .5, a.pos.getY() + 3.3, a.pos.getZ() + .5);
    h.assertTrue(
        prey.shell() == null && bird.surfacePrey(prey),
        "Shellless animal within .75 block of the real surface is accessible");
    prey.setPos(a.pos.getX() + .5, a.pos.getY() + 3.0, a.pos.getZ() + .5);
    h.assertTrue(
        !bird.surfacePrey(prey), "One-block-deep prey is excluded by the new .75 contract");
    bird.discard();
    done(h, a);
  }

  @GameTest(batch = "d23_hotfix", template = "empty", timeoutTicks = 80)
  public static void damagedGullBreaksSurveyAndEscapesAttacker(GameTestHelper h) {
    var a = arena(h, false);
    var bird = ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId = a.id;
    bird.genetics.set(Genome17.baseline());
    bird.hunger = 900;
    bird.energy = 950;
    bird.setHealth(bird.getMaxHealth());
    bird.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(bird);
    bird.debugStartSurvey(a);
    var attacker = animal(h, a, ShoreMorph.MUREX);
    attacker.debugPaused = true;
    double before = bird.distanceToSqr(attacker);
    bird.hurt(h.getLevel().damageSources().mobAttack(attacker), 1);
    h.runAfterDelay(
        40,
        () -> {
          h.assertTrue(
              bird.inspection().get("intent").getAsString().equals("ESCAPE")
                  && bird.inspection().get("waypointsRemaining").getAsInt() == 0,
              "Actual damage clears ambient commitment and selects safety Utility: "
                  + bird.inspection());
          h.assertTrue(
              bird.distanceToSqr(attacker) > before, "Escape moves physically away from attacker");
          bird.discard();
          done(h, a);
        });
  }
}
