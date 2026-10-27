package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

@GameTestHolder("taremon_diet_qa")
@PrefixGameTestTemplate(false)
public final class DietOxygenGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = -2; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -2 ? Blocks.STONE : y == -1 ? Blocks.SAND : Blocks.WATER)
                      .defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    TerrainFixture.resume(h.getLevel(), a, 2);
    return a;
  }

  private static ArticulatedBody animal(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph morph, boolean baby) {
    var c = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.genetics.set(Genome17.baseline());
    if (baby) c.born(Genome17.baseline(), null, .5);
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    c.setNoAi(true);
    c.hunger = 900;
    c.energy = 1000;
    c.setHealth(c.getMaxHealth());
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    if (baby && (morph.bivalve() || morph == ShoreMorph.PRAWN)) {
      var tag = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
      tag.putDouble("Development", .3);
      c.load(tag);
    }
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity v) v.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 180)
  public static void allNineAdultsConsumeAuthorizedFoodAndPayAssimilation(GameTestHelper h) {
    meals(h, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 180)
  public static void allNineSettledBabiesConsumeAuthorizedFoodAndPayAssimilation(GameTestHelper h) {
    meals(h, true);
  }

  private static void meals(GameTestHelper h, boolean baby) {
    var a = arena(h);
    long feedingCell =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.onEachTick(() -> a.spatial(h.getLevel()).request(feedingCell));
    var animals = new ArrayList<ArticulatedBody>();
    for (var m : ShoreMorph.values()) {
      var c = animal(h, a, m, baby);
      c.debugPause();
      animals.add(c);
    }
    h.runAfterDelay(
        50,
        () -> {
          for (var c : animals) {
            c.debugPause();
            c.energy = 1000;
            c.hunger = 900;
            c.metabolism.reserve = 0;
            c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
            c.setOnGround(true);
            long key =
                a.grid(h.getLevel().dimension().location().toString())
                    .cellAt(c.getX(), c.getY(), c.getZ());
            var cell = a.biology.cell(key);
            cell.known = cell.aquatic = cell.oxygenKnown = true;
            cell.phyto = cell.detritus = cell.zoo = 100;
            cell.abiotic = 100;
            var algae =
                a.biology.at(key).stream()
                    .filter(o -> o.kind == SessileOrganism.Kind.MACROALGAE)
                    .findFirst()
                    .orElseGet(() -> a.biology.spawn(key, SessileOrganism.Kind.MACROALGAE));
            algae.biomass = 16;
            a.spatial(h.getLevel()).request(key);
            h.assertTrue(
                !c.larvalDiet(), "Fixture must represent settled juvenile/adult: " + c.morph());
            int hungry = c.hunger;
            if (c.morph() == ShoreMorph.MUREX) {
              var prey = animal(h, a, ShoreMorph.CLAM, false);
              c.targetId = prey.getUUID();
              c.setState("FEED", "feed", "Physical paid tissue test");
              double body = prey.bodyMass();
              prey.hurt(c.damageSources().mobAttack(c), .5f);
              double removed = body - prey.bodyMass();
              h.assertTrue(removed > 0, "Actual attack removes prey tissue");
              h.assertTrue(
                  Math.abs(c.metabolism.reserve - removed * .85) < 1e-6,
                  "Murex assimilates actual removed prey tissue at .85");
              prey.discard();
            } else if (c.morph().bivalve()) {
              c.filterTicks = 100;
              c.foodDemand = 1;
              c.setState("FILTERING", "filter_cirri", "Paid species diet test");
              EcosystemData.settleLocal(h.getLevel(), a);
              h.assertTrue(
                  c.metabolism.reserve > 0, "Filter meal replenishes actual reserve: " + c.morph());
            } else {
              double paid = c.consumeLocalBiomass(1);
              h.assertTrue(
                  paid > 0 && c.metabolism.reserve > 0,
                  "Actual handled meal for "
                      + c.morph()
                      + " state="
                      + c.state()
                      + " paid="
                      + paid
                      + " alive="
                      + c.isAlive()
                      + " paused="
                      + c.paused()
                      + " in="
                      + a.contains(c)
                      + " algae="
                      + a.biology.macroalgaeMass(key)
                      + " detritus="
                      + cell.detritus
                      + " spatial="
                      + a.spatial(h.getLevel()).cached(key).loaded
                      + "/"
                      + a.spatial(h.getLevel()).cached(key).dirty
                      + "/"
                      + a.spatial(h.getLevel()).cached(key).aquatic);
            }
            h.assertTrue(c.hunger < hungry, "Actual meal reduces independent hunger: " + c.morph());
          }
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void realCellDepthDrivesPaidProducerOxygen(GameTestHelper h) {
    var a = arena(h);
    h.runAfterDelay(
        20,
        () -> {
          long key =
              a.grid(h.getLevel().dimension().location().toString())
                  .cellAt(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
          var scalar = a.environment(h.getLevel()).depth(key, true);
          h.assertTrue(scalar.available(), "Depth-Light comes from the actual cell environment");
          var lit = new CellResources(1);
          lit.known = lit.aquatic = true;
          lit.phyto = 20;
          lit.abiotic = 100;
          lit.oxygen = .2;
          lit.advance(20, true, scalar.value(), .5);
          h.assertTrue(lit.oxygen > .2, "Shallow real Depth-Light enables photosynthetic surplus");
          var dark = new CellResources(1);
          dark.known = dark.aquatic = true;
          dark.phyto = 20;
          dark.abiotic = 100;
          dark.oxygen = .2;
          dark.advance(20, true, 1, .5);
          h.assertTrue(dark.oxygen < .2, "Darkness consumes oxygen and does not photosynthesize");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void unpaidCourtEndsAtDeadlineAndPaidCourtEndsForBothParents(GameTestHelper h) {
    var a = arena(h);
    var c = animal(h, a, ShoreMorph.CLAM, false);
    var mate = animal(h, a, ShoreMorph.CLAM, false);
    c.age = 1000;
    c.reproduction.mate = mate.getUUID();
    mate.reproduction.mate = c.getUUID();
    c.reproduction.courtshipStarted = 800;
    c.metabolism.reserve = mate.metabolism.reserve = 0;
    h.assertTrue(
        !AnimalReproductionController.decide(c, a),
        "Insufficient actual tissue ends the attempt instead of looping after 200 ticks");
    h.assertTrue(
        c.reproduction.mate == null
            && mate.reproduction.mate == null
            && !c.state().equals("COURTSHIP")
            && !mate.state().equals("RECEPTIVE"),
        "Both unpaid participants clear the contact animation and link");
    c.reproduction.mate = mate.getUUID();
    mate.reproduction.mate = c.getUUID();
    c.reproduction.courtshipStarted = 800;
    c.metabolism.reserve = mate.metabolism.reserve = 1;
    var gestator = c.getUUID().compareTo(mate.getUUID()) > 0 ? c : mate;
    var father = gestator == c ? mate : c;
    h.assertTrue(
        AnimalReproductionController.decide(c, a) && gestator.reproduction.fertilized,
        "Recipient of the randomly assigned hermaphrodite pair is fertilized exactly once");
    h.assertTrue(
        !father.state().equals("RECEPTIVE") && !father.state().equals("COURTSHIP"),
        "Father also leaves courtship on success");
    double paid = gestator.reproduction.reservedMass;
    AnimalReproductionController.cancelCourt(c, mate);
    h.assertTrue(
        gestator.reproduction.fertilized && gestator.reproduction.reservedMass == paid,
        "Court cleanup never cancels an already paid pregnancy");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 100)
  public static void paidGestationContinuesDuringAnActualCoordinatedScene(GameTestHelper h) {
    var a = arena(h);
    var mother = animal(h, a, ShoreMorph.CHONKY_SHRIMP, false);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    shell.kind("mollusk_shell");
    shell.step(shell.total());
    shell.setPos(mother.position().add(0, 2, 0));
    var identity = shell.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    identity.putUUID("Ecosystem", a.id);
    shell.load(identity);
    h.getLevel().addFreshEntity(shell);
    mother.reproduction.reservedMass = 1;
    mother.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
    mother.reproduction.gestation = 10;
    h.assertTrue(CoordinatedScene.begin(CoordinatedScene.Kind.SHELL_PLAY, mother, shell, shell),
        "Real coordinated scene starts with unchanged participants and paid brood");
    h.runAfterDelay(60, () -> {
      h.assertTrue(mother.scene().active(), "Measurement really overlaps a coordinated scene: " + mother.inspectionHistory());
      h.assertTrue(mother.reproduction.fertilized && mother.reproduction.gestation >= 69,
          "Paid gestation advances at the real Anchor rate during the scene: " + mother.reproduction.gestation);
      h.assertTrue(mother.reproduction.reservedMass == 1, "Scene never charges gestation twice");
      done(h, a);
    });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 400)
  public static void allNinePaidPregnanciesAdvanceWithoutFoodAndSurviveUnrelatedActionsAndSave(
      GameTestHelper h) {
    var a = arena(h);
    // Isolate subjects physically: predatory mothers must not eat other gestating subjects.
    a.simulationRate(0);
    for (int i = 0; i < ShoreMorph.values().length; i++) {
      int cx = -12 + (i % 5) * 6, cz = -6 + (i / 5) * 6;
      for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -1; y <= 4; y++)
        h.getLevel().setBlock(a.pos.offset(cx + x, y, cz + z),
            (y == -1 ? Blocks.SAND : y == 4 || Math.abs(x) == 3 || Math.abs(z) == 3
                ? Blocks.GLASS : Blocks.WATER).defaultBlockState(), 2);
    }
    TerrainFixture.resume(h.getLevel(), a, 2);
    var mothers = new ArrayList<ArticulatedBody>();
    for (var morph : ShoreMorph.values()) {
      var c = animal(h, a, morph, false);
      int i = mothers.size();
      c.setPos(a.pos.getX() - 12 + (i % 5) * 6 + .5, a.pos.getY(), a.pos.getZ() - 6 + (i / 5) * 6 + .5);
      c.reproduction.reservedMass = 1;
      c.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
      c.reproduction.gestation = 10;
      c.setState("REST", "idle", "Pregnancy is not an exclusive movement state");
      mothers.add(c);
    }
    h.runAfterDelay(
        100,
        () -> {
          for (var c : mothers) {
            h.assertTrue(
                c.reproduction.fertilized && c.reproduction.gestation > 100,
                "Paid pregnancy progresses without edible local resources: "
                    + c.morph()
                    + " gestation="
                    + c.reproduction.gestation);
            var copy = ShoreContent.CREATURES.get(c.morph()).get().create(h.getLevel());
            copy.load(c.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            h.assertTrue(
                copy.reproduction.fertilized
                    && copy.reproduction.reservedMass == 1
                    && copy.reproduction.gestation == c.reproduction.gestation,
                "Activity switches and actual NBT preserve paid brood: " + c.morph());
            copy.discard();
            c.reproduction.gestation = 600;
            c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
            var support = AnimalReproductionController.localLaySupport(c, a, h.getLevel());
            h.assertTrue(
                support != null && AnimalReproductionController.decide(c, a, support),
                "Ready brood reaches real substrate: " + c.morph());
            h.assertTrue(
                !c.reproduction.fertilized
                    && c.reproduction.brood != null
                    && c.reproduction.reservedMass == 0,
                "All nine transfer reserved material into a real aggregate/clutch once: "
                    + c.morph());
            if (c.morph().bivalve()) a.biology.removeBivalveBrood(c.reproduction.brood);
          }
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 1000)
  public static void gullCourtDeadlineAndPoorHabitatPregnancyReachPersistentNest(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(0);
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = 0; y <= 3; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
    a.environment(h.getLevel()).invalidateAll();
    TerrainFixture.resume(h.getLevel(), a, 2);
    var mother = ShoreContent.GULL.get().create(h.getLevel());
    var father = ShoreContent.GULL.get().create(h.getLevel());
    for (var bird : List.of(mother, father)) {
      bird.ecosystemId = a.id;
      bird.genetics.set(Genome17.baseline());
      bird.age = 1000;
      bird.hunger = 500;
      bird.energy = 1000;
      bird.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      bird.setNoAi(true);
      h.getLevel().addFreshEntity(bird);
      a.participants.register(bird);
    }
    var sex = new net.minecraft.nbt.CompoundTag();
    sex.putString("Sex", "FEMALE");
    mother.life.load(sex);
    sex.putString("Sex", "MALE");
    father.life.load(sex);
    try {
      var court =
          FlightBody.class.getDeclaredMethod(
              "court", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      court.setAccessible(true);
      father.partnerId = mother.getUUID();
      mother.partnerId = father.getUUID();
      father.courtshipStarted = 800;
      mother.metabolism.reserve = father.metabolism.reserve = 0;
      h.assertTrue(
          !(boolean) court.invoke(father, h.getLevel(), a)
              && !father.action().equals("COURT")
              && !mother.action().equals("COURT"),
          "Both gulls finish unpaid court at deadline");
      father.partnerId = mother.getUUID();
      mother.partnerId = father.getUUID();
      father.courtshipStarted = 800;
      mother.metabolism.reserve = father.metabolism.reserve = 1;
      h.assertTrue(
          (boolean) court.invoke(father, h.getLevel(), a)
              && mother.reproduction.fertilized
              && !father.action().equals("COURT")
              && !mother.action().equals("COURT"),
          "Paid gull court terminates animation for both parents");
    } catch (ReflectiveOperationException e) {
      throw new RuntimeException(e);
    }
    var copy = ShoreContent.GULL.get().create(h.getLevel());
    copy.load(mother.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    h.assertTrue(
        copy.reproduction.fertilized && copy.reproduction.reservedMass == 1,
        "Gull paid pregnancy survives actual save/load");
    copy.discard();
    father.discard();
    h.runAfterDelay(
        850,
        () -> {
          h.assertTrue(
              mother.nestId != null
                  && !mother.reproduction.fertilized
                  && mother.reproduction.reservedMass == 0,
              "Real utility advances paid pregnancy into supported nest without food: "
                  + mother.inspectionHistory()
                  + " gestation="
                  + mother.reproduction.gestation);
          h.assertTrue(
              h.getLevel().getEntity(mother.nestId) instanceof GullNestEntity,
              "One persistent nest consumes reserved material");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 550)
  public static void pairedUtilityCannotLeaveBothAdultsWaitingInReceptive(GameTestHelper h) {
    var a = arena(h);
    var first = animal(h, a, ShoreMorph.CLAM, false);
    var second = animal(h, a, ShoreMorph.CLAM, false);
    for (var c : List.of(first, second)) {
      c.hunger = 100;
      c.energy = 1000;
      c.metabolism.reserve = 4;
      c.age = 1000;
      c.setNoGravity(true);
      // This case measures established adult courtship, not the independently paid
      // construction of a missing shell (which takes longer than this observation).
      c.debugCreateShell();
      h.assertTrue(c.shell() != null, "Established adult fixture has its native shell");
      c.shell().step(c.shell().total());
      c.forceDecision();
    }
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(first.getX(), first.getY(), first.getZ());
    var cell = a.biology.cell(key);
    cell.known = cell.aquatic = true;
    cell.phyto = cell.detritus = cell.abiotic = 1000;
    h.runAfterDelay(
        500,
        () -> {
          h.assertTrue(
              first.reproduction.fertilized
                  || second.reproduction.fertilized
                  || first.reproduction.brood != null
                  || second.reproduction.brood != null,
              "Actual paired utility progresses past receptive contact into paid fertilization: "
                  + first.inspectionHistory()
                  + " / "
                  + second.inspectionHistory());
          done(h, a);
        });
  }
}
