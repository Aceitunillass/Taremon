package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.AnimalReproductionController;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

@GameTestHolder("taremon_rework")
@PrefixGameTestTemplate(false)
public final class BehaviorHotfixGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h, boolean wet) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -1; y <= 2; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -1 ? Blocks.SAND : wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(2);
    return a;
  }

  private static ArticulatedBody animal(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m, int number) {
    var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    c.setUUID(new UUID(0, number));
    c.ecosystemId = a.id;
    c.genetics.set(Genome17.baseline());
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    c.hunger = 100;
    c.energy = 900;
    c.happiness = 1000;
    c.metabolism.reserve = 2;
    h.getLevel().addFreshEntity(c);
    c.debugPause();
    return c;
  }

  private static FlightBody bird(
      GameTestHelper h, EcosystemData.Anchor a, boolean female, int number) {
    var g = ShoreContent.GULL.get().create(h.getLevel());
    g.ecosystemId = a.id;
    g.genetics.set(Genome17.baseline());
    g.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    g.hunger = 100;
    g.energy = 900;
    g.happiness = 1000;
    g.metabolism.reserve = 2;
    var tag = new CompoundTag();
    g.life.save(tag);
    tag.putString("Sex", female ? "FEMALE" : "MALE");
    g.life.load(tag);
    h.getLevel().addFreshEntity(g);
    a.participants.register(g);
    return g;
  }

  private static Object invoke(Object object, String method, Class<?>[] signature, Object... args) {
    try {
      var m = object.getClass().getDeclaredMethod(method, signature);
      m.setAccessible(true);
      return m.invoke(object, args);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity v) v.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void reserveLossReleasesReciprocalUnpaidCourtsAcrossMorphs(GameTestHelper h) {
    var a = arena(h, true);
    int id = 100;
    for (var morph : ShoreMorph.values()) {
      var actor = animal(h, a, morph, id++);
      var peer = animal(h, a, morph, id++);
      actor.reproduction.mate = peer.getUUID();
      peer.reproduction.mate = actor.getUUID();
      actor.setState("COURTSHIP", "courtship", "QA paid readiness lost after contact");
      peer.setState("RECEPTIVE", "courtship", "QA reciprocal unpaid contact");
      actor.metabolism.reserve = 0;
      h.assertTrue(!AnimalReproductionController.decide(actor, a), "No unpaid brood: " + morph);
      h.assertTrue(actor.reproduction.mate == null && peer.reproduction.mate == null,
          "Both unpaid links released when actor loses readiness: " + morph);
      h.assertTrue(actor.state().equals("IDLE") && peer.state().equals("IDLE"),
          "Both unpaid poses released: " + morph);
      peer.reproduction.reservedMass = 1;
      peer.reproduction.fertilize(actor.genetics.genome(), actor.getUUID(), false);
      AnimalReproductionController.cancelCourt(actor, peer);
      h.assertTrue(peer.reproduction.fertilized && peer.reproduction.reservedMass == 1,
          "Readiness cleanup retains paid internal brood: " + morph);
      actor.discard();
      peer.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void losingSuitorCannotCancelAcceptedGestator(GameTestHelper h) {
    var a = arena(h, true);
    var winner = animal(h, a, ShoreMorph.CLAM, 1);
    var loser = animal(h, a, ShoreMorph.CLAM, 2);
    var recipient = animal(h, a, ShoreMorph.CLAM, 3);
    winner.reproduction.mate = recipient.getUUID();
    recipient.reproduction.mate = winner.getUUID();
    recipient.reproduction.courtshipStarted = 99;
    loser.reproduction.mate = recipient.getUUID();
    AnimalReproductionController.cancelCourt(loser, recipient);
    h.assertTrue(
        recipient.reproduction.mate.equals(winner.getUUID())
            && recipient.reproduction.courtshipStarted == 99,
        "Loser cannot reset recipient's selected paid/contact timeline");
    h.assertTrue(loser.reproduction.mate == null, "Only losing offer is released");
    h.assertTrue(
        !recipient.courtPartnerAvailable(loser) && recipient.courtPartnerAvailable(winner),
        "Recipient protects accepted pair");
    winner.discard();
    loser.discard();
    recipient.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void hermaphroditeRecipientOwnsAcceptanceAndGestation(GameTestHelper h) {
    var a = arena(h, true);
    var suitor = animal(h, a, ShoreMorph.CLAM, 10);
    var recipient = animal(h, a, ShoreMorph.CLAM, 20);
    suitor.reproduction.mate = recipient.getUUID();
    suitor.age = 100;
    AnimalReproductionController.decide(suitor, a);
    h.assertTrue(
        recipient.reproduction.mate == null && !recipient.reproduction.fertilized,
        "An offer never forcibly accepts for the recipient");
    recipient.reproduction.mate = suitor.getUUID();
    suitor.reproduction.courtshipStarted = 100;
    suitor.age = 299;
    AnimalReproductionController.decide(suitor, a);
    h.assertTrue(!recipient.reproduction.fertilized, "Full 200 contact ticks remain observable");
    suitor.age = 300;
    AnimalReproductionController.decide(suitor, a);
    h.assertTrue(
        recipient.reproduction.fertilized && !suitor.reproduction.fertilized,
        "Accepting hermaphrodite is the gestating recipient");
    h.assertTrue(recipient.reproduction.reservedMass == 1, "Exactly one paid brood");
    suitor.discard();
    recipient.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void femaleGullUtilityChoosesAmongMaleOffersAndFinishesCourt(GameTestHelper h) {
    var a = arena(h, false);
    GullCourtFixture.food(h, a);
    TerrainFixture.resume(h.getLevel(), a, 2);
    var female = bird(h, a, true, 1);
    var males = new ArrayList<FlightBody>();
    for (int i = 0; i < 3; i++) {
      var male = bird(h, a, false, i + 2);
      male.setPos(female.getX() + (i - 1) * .15, female.getY(), female.getZ() + .5 + i * .1);
      male.partnerId = female.getUUID();
      males.add(male);
    }
    h.startSequence()
        .thenWaitUntil(() -> h.assertTrue(h.getLevel().getEntity(female.getUUID()) == female
                && males.stream().allMatch(male -> h.getLevel().getEntity(male.getUUID()) == male),
            "The actual court participants are visible before sensing offers"))
        .thenExecute(() -> {
    for (var male : males) male.partnerId = female.getUUID();
    female.setYRot(0);
    female.yHeadRot = 0;
    // This focused case calls the decision boundary directly after publication.
    // Capture current offers instead of reusing the first-tick empty entity sample.
    female.age += 40;
    invoke(female, "senseGull",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(), a);
    invoke(
        female,
        "sampleHabitat",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    long beforeDecision = female.decisionState().brain.pulses;
    invoke(
        female,
        "decide",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(female.decisionState().brain.pulses == beforeDecision,
        "Accepting a court offer does not run a second physical motor during selection");
    Reef327GameTests.field(female, "nextDecision", 20L);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    female.tick();
    h.assertTrue(
        female.partnerId != null,
        "Female's real Utility selects one visible male offer: " + female.inspectionHistory()
            + " decision=" + female.biologicalDecision().debug());
    var chosen =
        males.stream().filter(v -> v.getUUID().equals(female.partnerId)).findFirst().orElseThrow();
    var loser = males.stream().filter(v -> v != chosen).findFirst().orElseThrow();
    female.courtshipStarted = 100;
    invoke(loser, "endCourt", new Class[] {FlightBody.class}, female);
    h.assertTrue(
        female.partnerId.equals(chosen.getUUID()) && female.courtshipStarted == 100,
        "Losing male cannot end selected female's court");
    chosen.setPos(female.position());
    chosen.age = 299;
    chosen.courtshipStarted = 100;
    invoke(
        chosen,
        "court",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(!female.reproduction.fertilized, "200 contact ticks required");
    chosen.age = 300;
    invoke(
        chosen,
        "court",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(
        female.reproduction.fertilized && female.partnerId == null && chosen.partnerId == null,
        "Selected court finishes once and retains paid gestation");
    done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void detachedMurexSpinesReturnOnlyExistingMineralMass(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.MUREX, 30);
    c.debugCreateShell();
    var shell = c.shell();
    shell.kind("murex_shell");
    shell.step(shell.total());
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(shell.getX(), shell.getY(), shell.getZ());
    var cell = a.biology.cell(key);
    double before = cell.abiotic;
    int initial = shell.mineralFragments();
    int detail = -1;
    for (int i = 0; i < shell.step(); i++)
      if (ShellSupports.parent(shell.kind(), i) >= 0) {
        detail = i;
        break;
      }
    h.assertTrue(detail >= 0, "Geometry includes real anchored details");
    int parent = ShellSupports.parent(shell.kind(), detail);
    shell.removeFragment(parent);
    h.assertTrue(
        !shell.fragmentPresent(detail),
        "Spine disappears when its actual attachment fragment is destroyed");
    h.assertTrue(
        Math.abs(cell.abiotic - before - (initial - shell.mineralFragments()) * .002) < 1e-9,
        "Cascade returns real mineral exactly once");
    double paid = cell.abiotic;
    h.assertTrue(
        !shell.removeFragment(parent) && cell.abiotic == paid,
        "Repeated destruction cannot mint matter");
    shell.discard();
    c.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 20)
  public static void stationarySocialWorkCostsEnergyButRestRecovers(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.HERMIT_CRAB, 40);
    c.energy = 500;
    c.setState("SOCIAL", "idle", "Test actual stationary action");
    invoke(c, "needs", new Class[] {});
    h.assertTrue(c.energy < 500, "Stationary socializing cannot generate free energy");
    c.energy = 500;
    c.setState("REST", "idle", "Actual recovery");
    invoke(c, "needs", new Class[] {});
    h.assertTrue(c.energy > 500, "REST alone recovers energy");
    c.discard();
    done(h, a);
  }
}

