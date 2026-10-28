package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

@GameTestHolder("taremon_animation_qa")
@PrefixGameTestTemplate(false)
public final class AnimationExpansionGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -5; x <= 5; x++)
      for (int z = -5; z <= 5; z++)
        h.getLevel().setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    TerrainFixture.resume(h.getLevel(), a, 2);
    return a;
  }

  private static ArticulatedBody creature(GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m) {
    var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    c.genetics.set(Genome17.baseline());
    c.setNoAi(true);
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    return c;
  }

  private static ShellEntity shell(GameTestHelper h, ArticulatedBody c) {
    var s = ShoreContent.SHELL.get().create(h.getLevel());
    s.kind("mollusk_shell");
    s.step(s.total());
    s.setPos(c.position());
    h.getLevel().addFreshEntity(s);
    s.attach(c);
    return s;
  }

  private static void field(Object o, String n, Object value) {
    try {
      var f = o.getClass().getDeclaredField(n);
      f.setAccessible(true);
      f.set(o, value);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static void invoke(Object o, String n, Class<?>[] signature, Object... args) {
    try {
      var m = o.getClass().getDeclaredMethod(n, signature);
      m.setAccessible(true);
      m.invoke(o, args);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity v) v.discard();
    for (var e :
        h.getLevel()
            .getEntitiesOfClass(
                ShellEntity.class, new net.minecraft.world.phys.AABB(a.pos).inflate(8)))
      e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void repeatedActualThreatDoesNotRestartStartle(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    var attacker = creature(h, a, ShoreMorph.CHONKY_SHRIMP);
    for (int i = 0; i < 8; i++)
      invoke(
          c,
          "rememberThreat",
          new Class[] {net.minecraft.world.entity.LivingEntity.class, double.class},
          attacker,
          .6);
    h.assertTrue(c.startleEvents == 1, "One edge cue for repeated same perceived threat");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void shellExchangeThreatKeepsOriginalOwnership(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    var original = shell(h, c);
    var other = shell(h, creature(h, a, ShoreMorph.HERMIT_CRAB));
    other.detach();
    field(c, "pendingShell", other.getUUID());
    c.setState(
        "SHELL_SWITCH",
        "shell_exchange",
        "test actual accepted switch interrupted before ownership event");
    var attacker = creature(h, a, ShoreMorph.CHONKY_SHRIMP);
    invoke(
        c,
        "rememberThreat",
        new Class[] {net.minecraft.world.entity.LivingEntity.class, double.class},
        attacker,
        .8);
    invoke(c, "tickActions", new Class[] {long.class}, c.simulationNow() + 12);
    h.assertTrue(
        c.shellId.equals(original.getUUID())
            && original.owner.equals(c.getUUID())
            && other.owner == null,
        "Threat cancels switch without false ownership or abandoned refuge");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void actualAcceptedShellExchangeChangesExactlyOneOwner(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    var old = shell(h, c);
    var other = Coordinated019GameTests.shell(h, a, c.position().add(0, 0, 1));
    field(c, "pendingShell", other.getUUID());
    c.setState("SHELL_SWITCH", "shell_exchange", "accepted switch");
    invoke(c, "tickActions", new Class[] {long.class}, c.simulationNow() + 8);
    h.assertTrue(c.scene().active() && c.shellId.equals(old.getUUID())
            && c.getUUID().equals(old.owner) && other.owner == null,
        "Dispatch starts the physical scene without transferring either shell early");
    Coordinated019GameTests.run(c, 600);
    h.assertTrue(
        c.shellId.equals(other.getUUID())
            && old.owner == null
            && c.getUUID().equals(other.owner)
            && !c.scene().active() && c.state().equals("IDLE"),
        "Contact completes exactly one exchange and releases the scene motor");
    var saved = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    copy.load(saved);
    h.assertTrue(other.getUUID().equals(copy.shellId) && !copy.scene().active(),
        "Reload retains the accepted shell without replaying the exchange");
    Coordinated019GameTests.run(c, 600);
    h.assertTrue(old.owner == null && c.getUUID().equals(other.owner)
            && other.getUUID().equals(c.shellId),
        "An ended scene cannot repeat or reverse the ownership transaction");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void missingShellCancelsTransferWithoutLosingRefuge(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    var old = shell(h, c);
    field(c, "pendingShell", UUID.randomUUID());
    c.setState("SHELL_SWITCH", "shell_exchange", "candidate unloaded");
    invoke(c, "tickActions", new Class[] {long.class}, c.simulationNow() + 8);
    h.assertTrue(
        c.shellId.equals(old.getUUID()) && old.owner.equals(c.getUUID()),
        "Unloaded or vanished target must retain old refuge");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void filterRetractionAndInterruptedBurrowUseRealState(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.CLAM);
    c.setState("FILTERING", "filter_cirri", "actual filtration");
    h.assertTrue(c.visualAnimation().equals("filter_cirri"), "Filter routed");
    c.setState("RETRACTING", "retract", "actual safety");
    h.assertTrue(
        c.visualAnimation().equals("retract"), "Filter cannot keep playing through withdrawal");
    c.setState("BURROWING", "burrow", "actual excavation");
    c.setState("EMERGING", "emerge", "interrupted excavation");
    invoke(c, "tickActions", new Class[] {long.class}, c.simulationNow() + 24);
    h.assertTrue(
        !c.state().equals("BURIED"), "Interrupted burrowing does not complete in the background");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void displaySwitchesToActualAttackClip(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.CHONKY_SHRIMP);
    c.setState("TERRITORIAL_DISPLAY", "territorial_display", "display");
    h.assertTrue(c.visualAnimation().equals("territorial_display"), "Display activated");
    c.setState("TERRITORIAL_FIGHT", "attack", "contact strike");
    h.assertTrue(c.visualAnimation().equals("attack"), "Attack replaces hold display");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void zeroFoodCannotAnimateSuccessfulChickDelivery(GameTestHelper h) {
    var a = arena(h);
    var parent = ShoreContent.GULL.get().create(h.getLevel());
    var child = ShoreContent.GULL.get().create(h.getLevel());
    parent.ecosystemId = a.id;
    parent.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    child.setPos(parent.position());
    h.getLevel().addFreshEntity(parent);
    h.getLevel().addFreshEntity(child);
    child.newborn(a.id, null, parent.getUUID(), null, Genome17.baseline(), .1);
    a.participants.register(parent);
    a.participants.register(child);
    GullFeedingFixture.prepare(h, a, parent, child);
    h.assertTrue(
        !parent.deliverToChick(child) && !child.action().equals("CHICK_RECEIVE"),
        "No paid food, no successful delivery animation");
    parent.carriedFood = .02;
    int hunger = child.hunger;
    double stock = child.metabolism.reserve;
    h.assertTrue(parent.deliverToChick(child), "Paid scene starts before the contact keyframe");
    h.runAfterDelay(60, () -> {
    h.assertTrue(
        child.action().equals("CHICK_RECEIVE")
            && parent.carriedFood == 0
            && child.hunger < hunger
            && child.metabolism.reserve > stock,
        "Actual parcel is paid and assimilated before receive cue");
    parent.hurt(parent.damageSources().mobAttack(creature(h, a, ShoreMorph.CHONKY_SHRIMP)), .1f);
    h.assertTrue(
        parent.startleEvents == 1, "Actual parental damage raises bounded defensive presentation");
    done(h, a);
    });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void transientCuesDoNotReappearFromSaveLoad(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.TURBAN_SNAIL);
    c.handleEntityEvent(AnimationCue.STARTLE);
    var t = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
    copy.load(t);
    h.assertTrue(copy.activeVisualCue() == 0, "Loading does not replay a consumed one-shot");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void exhaustedHermitRestsAndRecoversInsteadOfIdling(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    shell(h, c);
    c.energy = 0;
    c.hunger = 990;
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        c.biologicalIntent().equals("REST") && !c.state().equals("IDLE"),
        "Exhaustion must execute recovery, not unaffordable food or idle");
    // Complete the physical shelter transition before integrating needs, as tick() does.
    invoke(c, "tickTransitions", new Class[] {long.class}, c.simulationNow() + 16);
    int before = c.energy;
    invoke(c, "needs", new Class[] {});
    h.assertTrue(c.energy > before, "Actual existing rest metabolism restores energy");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void actualSafeGroomIsPaidBoundedAndThreatInterruptible(GameTestHelper h) {
    var a = arena(h);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    var refuge = shell(h, c);
    for (int x = -5; x <= 5; x++)
      for (int z = -5; z <= 5; z++)
        if (Math.abs(x) > 1 || Math.abs(z) > 1)
          h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
    c.energy = 700;
    c.hunger = 200;
    c.metabolism.reserve = 0;
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        c.state().equals("SHELL_GROOM") && c.energy <= 695,
        "Actual safe maintenance is selected and pays activation plus maintenance");
    invoke(c, "tickActions", new Class[] {long.class}, c.simulationNow() + 80);
    h.assertTrue(
        !c.state().equals("SHELL_GROOM") && refuge.owner.equals(c.getUUID()),
        "Maintenance finishes without ownership or durability changes");
    c.energy = 0;
    c.hunger = 990;
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow() + 81);
    h.assertTrue(!c.state().equals("SHELL_GROOM"), "Exhaustion cannot select maintenance");
    done(h, a);
  }

  private static Object get(Object o, String n) {
    try {
      var f = o.getClass().getDeclaredField(n);
      f.setAccessible(true);
      return f.get(o);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static void ground(GameTestHelper h, EcosystemData.Anchor a) {
    for (int x = -10; x <= 10; x++)
      for (int z = -10; z <= 10; z++)
        h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void knownHundredthImprovementPersistsAcrossWorseCellsAndRepeats(GameTestHelper h) {
    var a = arena(h);
    ground(h, a);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    shell(h, c);
    c.energy = 700;
    c.hunger = 200;
    c.metabolism.reserve = 0;
    field(c, "habitat", new HabitatProfiles.Result(.62, "test", "local observation", Map.of()));
    var memory = (HabitatMemory) get(c, "habitatMemory");
    var first = c.position().add(3, 0, 0);
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(first.x, first.y, first.z);
    memory.observe(key, .63, 0, c.age, first);
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    String target = c.biologicalTarget();
    h.assertTrue(
        c.biologicalIntent().equals("HABITAT")
            && target.equals("block:" + BlockPos.containing(first).asLong()),
        "0.62 seeks personally observed 0.63");
    field(c, "habitat", new HabitatProfiles.Result(.4, "test", "worse transit cell", Map.of()));
    c.age += 20;
    ((com.taremon.anchorlib.time.SimulationTime) get(c, "simulationTime"))
        .restore((c.simulationNow() + 20) * 2);
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        target.equals(c.biologicalTarget()),
        "Worse intermediate cell does not reset the committed destination");
    c.setPos(first);
    field(c, "habitat", new HabitatProfiles.Result(.63, "test", "arrived", Map.of()));
    var second = first.add(0, 0, 3);
    long next =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(second.x, second.y, second.z);
    c.age += 20;
    ((com.taremon.anchorlib.time.SimulationTime) get(c, "simulationTime"))
        .restore((c.simulationNow() + 20) * 2);
    memory.observe(next, .64, 0, c.age, second);
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        c.biologicalIntent().equals("HABITAT")
            && c.biologicalTarget().equals("block:" + BlockPos.containing(second).asLong()),
        "After 0.63 arrival seeks 0.64 without idle");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void unknownHabitatSearchDoesNotRequirePerfectStats(GameTestHelper h) {
    var a = arena(h);
    ground(h, a);
    var c = creature(h, a, ShoreMorph.HERMIT_CRAB);
    c.energy = 750;
    c.hunger = 200;
    c.metabolism.reserve = 0;
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        c.biologicalIntent().equals("EXPLORE") && c.state().equals("EXPLORE_HABITAT"),
        "Unknown local habitat survey is selected without 0.8 energy gate");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 80)
  public static void gullHabitatSearchIsARealPurposefulRoute(GameTestHelper h) {
    var a = arena(h);
    ground(h, a);
    var bird = ShoreContent.GULL.get().create(h.getLevel());
    bird.ecosystemId = a.id;
    bird.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    bird.setNoAi(true);
    bird.setOnGround(true);
    bird.genetics.set(Genome17.baseline());
    bird.energy = 850;
    bird.hunger = 200;
    bird.metabolism.reserve = 0;
    bird.reproduction.fertilized = true;
    h.getLevel().addFreshEntity(bird);
    a.participants.register(bird);
    field(bird, "habitat", new HabitatProfiles.Result(.62, "test", "observed", Map.of()));
    var memory = (HabitatMemory) get(bird, "habitatMemory");
    var at = bird.position().add(3, 0, 0);
    memory.observe(
        a.grid(h.getLevel().dimension().location().toString()).cellAt(at.x, at.y, at.z),
        .63,
        0,
        (long) bird.ecologicalTime(),
        at);
    invoke(
        bird,
        "decide",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    // Reproduce the scheduler boundary: acceptance is not physical execution.
    h.assertTrue(bird.decisionState().brain.pulses == 0,
        "Selecting a gull proposal does not run its body motor");
    field(bird, "nextDecision", 20L);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    bird.tick();
    h.assertTrue(
        bird.biologicalIntent().equals("IMPROVE_HABITAT")
            && !bird.action().equals("IDLE")
            && !((java.util.Deque<?>) get(bird, "flightRoute")).isEmpty(),
        "Gull chooses a bounded route to its remembered 0.63 habitat: "
            + bird.biologicalIntent()
            + " / "
            + bird.action()
            + " / "
            + bird.biologicalDecision().debug());
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 160)
  public static void molluskActuallyExploresInsideSmallPreviouslyVisitedPond(GameTestHelper h) {
    var a = arena(h);
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++)
        for (int y = 0; y <= 1; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    var c = creature(h, a, ShoreMorph.TURBAN_SNAIL);
    c.energy = 790;
    c.hunger = 200;
    c.metabolism.reserve = 0;
    field(c, "habitat", new HabitatProfiles.Result(0, "test", "no known improvement", Map.of()));
    var memory = (HabitatMemory) get(c, "habitatMemory");
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(a.pos.offset(x, 0, z));
        memory.observe(
            a.grid(h.getLevel().dimension().location().toString()).cellAt(at.x, at.y, at.z),
            0,
            0,
            c.simulationNow(),
            at);
      }
    invoke(
        c,
        "utilityAct",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        c.simulationNow());
    h.assertTrue(
        c.biologicalIntent().equals("EXPLORE")
            && c.state().equals("EXPLORE_HABITAT")
            && !c.biologicalTarget().isEmpty(),
        "Small known pond must offer a concrete route, not perpetual Assess habitat / None: "
            + c.state()
            + " / "
            + c.biologicalTarget());
    var origin = c.position();
    c.setNoAi(false);
    h.succeedWhen(
        () -> {
          h.assertTrue(
              c.position().distanceToSqr(origin) > .04,
              "Mollusk must physically move, not just claim to explore");
          done(h, a);
        });
  }
}
