package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_coordinated019_qa")
@PrefixGameTestTemplate(false)
public final class Coordinated019GameTests {
  static ArticulatedBody creature(GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m, Vec3 at) {
    var e = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos(at);
    e.setNoAi(true);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  static ShellEntity shell(GameTestHelper h, EcosystemData.Anchor a, Vec3 at) {
    var s = ShoreContent.SHELL.get().create(h.getLevel());
    s.kind("turban_snail_shell");
    s.step(s.total());
    s.quality(900);
    Reef327GameTests.field(s, "ecosystemId", a.id);
    s.setPos(at);
    h.getLevel().addFreshEntity(s);
    return s;
  }

  static ForagingBody whale(GameTestHelper h, EcosystemData.Anchor a, Vec3 at) {
    return expansion(h, a, FaunaMorph.BLUE_WHALE, at);
  }

  static ForagingBody expansion(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m, Vec3 at) {
    var e = (ForagingBody) ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setNoAi(true);
    e.setPos(at);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    var c = Reef327GameTests.cell(h, a, e);
    Reef327GameTests.field(e, "cell", c);
    Reef327GameTests.field(
        e,
        "cellKey",
        a.grid(h.getLevel().dimension().location().toString()).cellAt(at.x, at.y, at.z));
    Reef327GameTests.field(e, "air", 1.);
    return e;
  }

  static Vec3 center(EcosystemData.Anchor a) {
    return Vec3.atBottomCenterOf(a.pos).add(0, .01, 0);
  }

  static void run(Mob owner, int count) {
    var s = ((SceneActor) owner).scene();
    for (int i = 0; i < count && s.active(); i++) s.tick(owner, 1);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void allNewBodiesSurviveIdentityAndNativeBoundingBoxReload(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var m :
        new ShoreMorph[] {ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH}) {
      var e = creature(h, a, m, center(a));
      var box = e.getBoundingBox();
      h.assertTrue(
          box.getZsize() > box.getXsize(),
          "Native slender shrimp body, not a length-sized sphere: " + m);
      var copy = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.morph() == m
              && copy.getUUID().equals(e.getUUID())
              && copy.genetics.genome().equals(e.genetics.genome()),
          "Full identity/genome reload " + m);
      e.setYRot(90);
      e.setPos(e.position());
      h.assertTrue(
          e.getBoundingBox().getXsize() > e.getBoundingBox().getZsize(),
          "Body collision envelope follows orientation " + m);
      e.discard();
    }
    for (var m : new FaunaMorph[] {FaunaMorph.DEEP_HAGFISH, FaunaMorph.DEEP_SEA_CUCUMBER}) {
      var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(center(a));
      var copy = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.morph() == m && copy.getUUID().equals(e.getUUID()),
          "Deep ecotype uses the real persistent body " + m);
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void unlikeShrimpCannotPayForMixedFertilization(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mom = creature(h, a, ShoreMorph.MANTIS_SHRIMP, center(a));
    var dad = creature(h, a, ShoreMorph.PRAWN, center(a).add(1, 0, 0));
    mom.lifeHistory.sex(AnimalLifeHistory.Sex.FEMALE);
    dad.lifeHistory.sex(AnimalLifeHistory.Sex.MALE);
    mom.metabolism.reserve = dad.metabolism.reserve = 2;
    mom.reproduction.mate = dad.getUUID();
    dad.reproduction.mate = mom.getUUID();
    Reef327GameTests.field(
        mom,
        "habitat",
        new HabitatProfiles.Result(1, "temperature", "", Map.of("temperature", 1.)));
    Reef327GameTests.field(
        dad,
        "habitat",
        new HabitatProfiles.Result(1, "temperature", "", Map.of("temperature", 1.)));
    double before = mom.metabolism.reserve + dad.metabolism.reserve;
    AnimalReproductionController.decide(mom, a);
    h.assertTrue(
        !mom.reproduction.fertilized
            && !dad.reproduction.fertilized
            && before == mom.metabolism.reserve + dad.metabolism.reserve,
        "Different morphs cannot spend reserves on shared-guild fertilization");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void hermitChangesOneRealShellThroughAContinuousExposure(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB, center(a));
    var old = shell(h, a, c.position());
    old.attach(c);
    var next = shell(h, a, c.position().add(0, 0, 1));
    h.assertTrue(
        c.getUUID().equals(old.owner) && next.protectsHermit(c), "Both real shells are suitable");
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.HERMIT_EXCHANGE, c, next, next),
        "Shared exchange starts");
    Vec3 previous = c.position();
    boolean exposed = false;
    int updates = 0;
    for (int i = 0; i < 600 && c.scene().active(); i++) {
      c.scene().tick(c, 1);
      h.assertTrue(c.position().distanceTo(previous) < .141, "No one-tick body teleport");
      if (c.shellId == null) exposed = true;
      previous = c.position();
      updates++;
    }
    h.assertTrue(
        exposed
            && updates > 60
            && next.getUUID().equals(c.shellId)
            && old.owner == null
            && c.getUUID().equals(next.owner),
        "Exit old housing, exposed abdomen, enter new housing; same two shell UUIDs");
    var tag = c.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    copy.load(tag);
    h.assertTrue(
        copy.shellId.equals(next.getUUID()) && !copy.scene().active(),
        "Reload keeps committed ownership without replaying choreography");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void contactFeedingPaysOnlyAtTheBeaksAndOnlyOnce(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var parent = ShoreContent.GULL.get().create(h.getLevel());
    var child = ShoreContent.GULL.get().create(h.getLevel());
    parent.ecosystemId = a.id;
    parent.setNoAi(true);
    child.setNoAi(true);
    parent.setPos(center(a).add(0, 5, 0));
    child.newborn(a.id, null, parent.getUUID(), null, Genome17.baseline(), .1);
    child.setPos(parent.position().add(0, 0, .8));
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 3; z++)
        h.getLevel()
            .setBlock(parent.blockPosition().offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
    h.getLevel().addFreshEntity(parent);
    h.getLevel().addFreshEntity(child);
    a.participants.register(parent);
    a.participants.register(child);
    parent.carriedFood = .05;
    child.hunger = 800;
    int hungry = child.hunger;
    h.assertTrue(
        parent.deliverToChick(child) && parent.carriedFood == .05,
        "Starting a scene cannot deliver remote food");
    run(parent, 700);
    h.assertTrue(
        Math.abs(parent.carriedFood - .03) < 1e-12 && child.hunger < hungry,
        "One .02 parcel, paid at beak contact after approach");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void nursingUsesMammaryContactAndFiniteMaternalReserves(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mom = whale(h, a, center(a).add(0, 1, 0));
    var child = whale(h, a, center(a).add(2, 1, 0));
    mom.lifeHistory.sex(AnimalLifeHistory.Sex.FEMALE);
    child.born(Genome17.baseline(), mom.getUUID(), UUID.randomUUID(), 1);
    Reef327GameTests.field(child, "hunger", .8);
    mom.metabolism.reserve = 1;
    double before = mom.metabolism.reserve;
    h.assertTrue(
        mom.nurse(child, 20) == 0, "Overlapping broad hitboxes do not authorize remote milk");
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_NURSE, child, mom, null),
        "Own mother/calf share the nursing timeline");
    run(child, 700);
    h.assertTrue(
        mom.metabolism.reserve < before && mom.metabolism.reserve >= 0,
        "Milk is paid by the real mother after aligning at her mammary socket");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void solidTerrainAbortsNursingWithoutRemoteNutrition(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mom = whale(h, a, center(a).add(-1, 1, 0));
    var child = whale(h, a, center(a).add(3, 1, 0));
    mom.lifeHistory.sex(AnimalLifeHistory.Sex.FEMALE);
    child.born(Genome17.baseline(), mom.getUUID(), UUID.randomUUID(), 1);
    Reef327GameTests.field(child, "hunger", .8);
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_NURSE, child, mom, null),
        "Begin before obstruction");
    for (int y = 0; y < 4; y++)
      for (int z = -3; z <= 3; z++)
        h.getLevel().setBlock(a.pos.offset(1, y, z), Blocks.STONE.defaultBlockState(), 2);
    double before = mom.metabolism.reserve;
    run(child, 600);
    h.assertTrue(
        !child.scene().active()
            && mom.metabolism.reserve == before
            && child.getX() > a.pos.getX() + 1,
        "World collision stays authoritative; failed alignment cannot transfer milk");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void whaleTouchAndMotherCalfPlayCompleteWithoutReplacingTheAnimals(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mom = whale(h, a, center(a).add(0, 1, 0));
    var peer = whale(h, a, center(a).add(2, 1, 0));
    var id = peer.getUUID();
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_TOUCH, peer, mom, null),
        "Touch scene starts");
    run(peer, 700);
    h.assertTrue(
        !peer.scene().active() && peer.getUUID().equals(id),
        "Actual whales finish their gentle contact");
    h.assertTrue(
        peer.scene().inspect().get("clock").getAsDouble() >= 144,
        "Touch reaches its action and separation endpoint: " + peer.scene().inspect());
    h.assertTrue(
        !peer.getBoundingBox().intersects(mom.getBoundingBox()),
        "Participants physically separate before ordinary collisions resume: "
            + peer.scene().inspect()
            + " peer="
            + peer.getBoundingBox()
            + " mom="
            + mom.getBoundingBox());
    peer.discard();
    mom.scene().tick(mom, 120);
    var calf = whale(h, a, center(a).add(2, 1, 0));
    calf.born(Genome17.baseline(), mom.getUUID(), UUID.randomUUID(), 1);
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_PLAY, calf, mom, null),
        "Mother/calf play starts");
    Vec3 start = calf.position();
    var calfId = calf.getUUID();
    double farthest = 0;
    for (int step = 0; step < 2800 && calf.scene().active(); step++) {
      calf.scene().tick(calf, 1);
      farthest = Math.max(farthest, calf.position().distanceToSqr(start));
    }
    h.assertTrue(
        !calf.scene().active() && farthest > 1 && calf.getUUID().equals(calfId),
        "Calf physically follows its native-sized circle and keeps its identity: "
            + calf.scene().inspect()
            + " farthest="
            + farthest);
    h.assertTrue(
        calf.scene().inspect().get("clock").getAsDouble() >= 224,
        "Play completes its full shared timeline: " + calf.scene().inspect());
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void hagfishConsumesActualCadaverAtContact(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var hag = expansion(h, a, FaunaMorph.HAGFISH, center(a).add(0, .4, 0));
    var corpse = ShoreContent.CARCASS.get().create(h.getLevel());
    corpse.initializeFauna(a.id, UUID.randomUUID(), "forager_fish", 1);
    corpse.setPos(hag.position().add(0, 0, 1));
    h.getLevel().addFreshEntity(corpse);
    a.participants.register(corpse);
    var id = corpse.getUUID();
    double before = corpse.mass();
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.HAGFISH_FEED, hag, corpse, null),
        "Hagfish locks onto the real corpse");
    run(hag, 700);
    h.assertTrue(
        corpse.mass() < before && corpse.mass() >= 0 && corpse.getUUID().equals(id),
        "Anchored bites consume finite existing tissue, not a visual duplicate");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void shellContestHasOneOwnerAndLeavesTheOldShellEmpty(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var winner = creature(h, a, ShoreMorph.HERMIT_CRAB, center(a));
    var other = creature(h, a, ShoreMorph.HERMIT_CRAB, center(a).add(1.2, 0, 0));
    Reef327GameTests.field(winner, "bodyMass", 4.);
    Reef327GameTests.field(other, "bodyMass", 1.);
    var old = shell(h, a, winner.position());
    old.attach(winner);
    var prize = shell(h, a, other.position());
    prize.attach(other);
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.HERMIT_CONTEST, winner, other, prize),
        "Actual pair shares contest");
    run(winner, 800);
    h.assertTrue(
        winner.getUUID().equals(prize.owner) && other.shellId == null && old.owner == null,
        "One existing shell changes owner only after forceful contact; no duplicated housing");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void chonkyManipulatesTheSameShellAndCancelsWhenThePropDisappears(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c = creature(h, a, ShoreMorph.CHONKY_SHRIMP, center(a).add(0, 1, 0));
    var prop = shell(h, a, c.position().add(0, .2, .4));
    var id = prop.getUUID();
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.SHELL_PLAY, c, prop, prop),
        "Real empty shell is reserved for manipulation");
    run(c, 100);
    h.assertTrue(
        prop.getUUID().equals(id) && prop.sceneManipulator() == c.getId(),
        "Prop follows the manipulation curve with its original UUID");
    prop.discard();
    c.scene().tick(c, 1);
    h.assertTrue(!c.scene().active(), "Removing a prop cancels the actor reservation");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void mantisStrikeDoesNotRemoveWaterOrActBeforeItsImpact(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mantis = creature(h, a, ShoreMorph.MANTIS_SHRIMP, center(a));
    var target = creature(h, a, ShoreMorph.HERMIT_CRAB, center(a).add(0, 0, 2));
    float health = target.getHealth();
    var water = h.getLevel().getFluidState(a.pos.above());
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.MANTIS_DEFEND, mantis, target, null),
        "Defensive shared encounter starts");
    h.assertTrue(target.getHealth() == health, "No early damage during scene reservation");
    run(mantis, 700);
    h.assertTrue(
        target.getHealth() < health && h.getLevel().getFluidState(a.pos.above()).equals(water),
        "Real impact damages its target once; cavitation does not delete water");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void murexDrillsTheSelectedRealClamWithoutRemoteBoreDamage(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var murex = creature(h, a, ShoreMorph.MUREX, center(a));
    var clam = creature(h, a, ShoreMorph.CLAM, center(a).add(0, 0, 1.4));
    clam.debugCreateShell();
    var sh = clam.shell();
    sh.step(sh.total());
    int before = sh.voxels.presentCount(sh.step());
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.MUREX_DRILL, murex, clam, sh),
        "Shared selected shell contact begins");
    h.assertTrue(sh.voxels.presentCount(sh.step()) == before, "No bore before contact");
    run(murex, 1000);
    h.assertTrue(
        sh.voxels.presentCount(sh.step()) < before,
        "Actual selected shell fragments are removed during drilling");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void mantisExcavatesOneLoadedSoftBlockAtATimeAndSavesItsRealChamber(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c = creature(h, a, ShoreMorph.MANTIS_SHRIMP, center(a));
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        h.getLevel().setBlock(a.pos.offset(x, -3, z), Blocks.STONE.defaultBlockState(), 2);
        for (int y = -2; y <= -1; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.SAND.defaultBlockState(), 2);
      }
    var burrow = new ShrimpBurrow();
    int water = 0;
    for (int i = 0; i < 18; i++) {
      h.assertTrue(
          burrow.decide(c, a, i * 20), "Each construction pass handles one loaded sediment block");
      int count = 0;
      for (int x = -1; x <= 1; x++)
        for (int z = -1; z <= 1; z++)
          for (int y = -2; y <= -1; y++)
            if (h.getLevel()
                .getFluidState(a.pos.offset(x, y, z))
                .is(net.minecraft.tags.FluidTags.WATER)) count++;
      h.assertTrue(count == water + 1, "Excavation cannot remove the whole chamber in one update");
      water = count;
    }
    h.assertTrue(burrow.built(), "Real 3x2x3 flooded chamber completed");
    var t = new CompoundTag();
    burrow.save(t);
    var copy = new ShrimpBurrow();
    copy.load(t);
    h.assertTrue(
        copy.built() && copy.site().equals(burrow.site()),
        "Exact shelter persists; no duplicate excavation");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void crayfishHatchlingsRemainAssociatedWithTheirRealMother(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var mom = creature(h, a, ShoreMorph.CRAYFISH, center(a));
    var child = creature(h, a, ShoreMorph.CRAYFISH, center(a).add(1, 0, 0));
    child.born(Genome17.baseline(), mom.getUUID(), .1);
    h.assertTrue(
        child.attachedYoung() && !child.pelagicBaby(),
        "Crayfish has maternal benthic development, never a free planktonic larva");
    Reef327GameTests.call(child, "followAttachedYoung", new Class[] {});
    h.assertTrue(
        child.distanceToSqr(mom) < .2, "Young moves to an actual maternal attachment socket");
    var tag = child.saveWithoutId(new CompoundTag());
    var restored = ShoreContent.CREATURES.get(ShoreMorph.CRAYFISH).get().create(h.getLevel());
    restored.load(tag);
    h.assertTrue(
        restored.attachedYoung() && restored.motherId.equals(mom.getUUID()),
        "Mother/development association survives save");
    mom.discard();
    h.assertTrue(!child.attachedYoung(), "Dead mother releases the actual hatchling");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 30)
  public static void corpseContactNeverInjectsPassivePushAndFeedingStillAllowsContact(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var hag = expansion(h, a, FaunaMorph.HAGFISH, center(a).add(0, .4, 0));
    var corpse = Feeding019GameTests.corpse(h, a, hag.position().add(0, 0, 1));
    corpse.push(hag);
    h.assertTrue(
        corpse.getDeltaMovement().horizontalDistanceSqr() == 0,
        "ordinary corpses do not inject passive impulses");
    corpse.setDeltaMovement(Vec3.ZERO);
    hag.setDeltaMovement(Vec3.ZERO);
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.HAGFISH_FEED, hag, corpse, null),
        "actual feeding contact starts");
    corpse.push(hag);
    hag.push(corpse);
    h.assertTrue(
        corpse.getDeltaMovement().lengthSqr() == 0 && hag.getDeltaMovement().lengthSqr() == 0,
        "neither vanilla push entry point displaces a coordinated feeding pair");
    h.assertTrue(
        !corpse.canCollideWith(hag) && !hag.canCollideWith(corpse),
        "contact exception is symmetric");
    var stranger = expansion(h, a, FaunaMorph.FORAGER_FISH, corpse.position().add(.2, 0, 0));
    corpse.push(stranger);
    h.assertTrue(
        corpse.getDeltaMovement().horizontalDistanceSqr() == 0,
        "unrelated animals do not passively push corpses either");
    Reef327GameTests.done(h, a);
  }
}
