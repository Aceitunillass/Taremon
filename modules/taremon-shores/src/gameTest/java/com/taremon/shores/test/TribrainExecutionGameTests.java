package com.taremon.shores.test;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_tribrain_qa")
@PrefixGameTestTemplate(false)
public final class TribrainExecutionGameTests {
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=60)
  public static void neverObservedSpatialCellsDoNotHoldResumeButEditedObservedCellsStillMustValidate(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var level = h.getLevel();
    var spatial = a.spatial(level);
    var grid = a.grid(level.dimension().location().toString());
    var observed = new ArrayList<Long>();
    var unobserved = new ArrayList<Long>();
    for (int i = 0; i < grid.count() && (observed.size() < 4 || unobserved.size() < 20); i++) {
      long key = grid.cellKey(i);
      if (!spatial.loaded(key)) continue;
      var input = spatial.request(key);
      if (input.scanned) observed.add(key);
      else if (input.dirty) unobserved.add(key);
    }
    h.assertTrue(!observed.isEmpty() && unobserved.size() >= 8,
        "The real scan budget leaves some loaded cells materialized but never observed");
    h.assertTrue(spatial.prepareStructure(),
        "Unobserved cells remain queued for bounded scans, not structural revalidation");
    long key = observed.get(0);
    var layout = grid.layout();
    spatial.invalidate(new net.minecraft.core.BlockPos(
        (int) layout.minX(key) + 1, (int) layout.minY(key) + 1, (int) layout.minZ(key) + 1));
    h.assertTrue(spatial.cached(key).dirty && spatial.cached(key).scanned,
        "An actually observed cell becomes stale when its terrain changes");
    h.assertTrue(!spatial.prepareStructure(),
        "The exhausted scan budget cannot release a stale previously observed cell");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void structuralPreparationSkipsCellsOutsideTheWorldBuildHeight(GameTestHelper h) {
    var level = h.getLevel();
    var fixture = h.absolutePos(new net.minecraft.core.BlockPos(32, 20, 32));
    var position = new net.minecraft.core.BlockPos(fixture.getX(), level.getMinBuildHeight() + 2, fixture.getZ());
    var a = EcosystemData.get(level).add(position, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Real Anchor crosses the native lower world boundary");
    a.simulationRate(0);
    for (int x : new int[] {-2, 2}) for (int z : new int[] {-2, 2})
      level.getChunkAt(position.offset(x, 0, z));
    var grid = a.grid(level.dimension().location().toString());
    long outside = grid.cellAt(position.getX(), level.getMinBuildHeight() - 4, position.getZ());
    long inside = grid.cellAt(position.getX(), level.getMinBuildHeight() + 5, position.getZ());
    h.assertTrue(grid.containsCell(outside), "The out-of-world cell is inside the actual Anchor geometry");
    var spatial = a.spatial(level);
    var unavailable = spatial.request(outside);
    h.assertTrue(unavailable != null && !unavailable.loaded && unavailable.dirty,
        "Existing horizontal chunks cannot make an out-of-world resource cell available");
    var environment = a.environment(level);
    environment.cell(inside);
    spatial.request(inside);
    TerrainFixture.resume(level, a, 2);
    h.assertTrue(!a.paused() && !a.structure().preparing()
        && spatial.cached(inside).loaded && !spatial.cached(inside).dirty
        && environment.cell(inside).temperature().available(),
        "An unscannable cell cannot starve real loaded cells or hold Resume forever");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void structuralPreparationDoesNotExtendTheBackgroundEcologicalSurvey(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var spatial = a.spatial(h.getLevel());
    spatial.request(0);
    a.simulationRate(2);
    h.assertTrue(a.structure().preparing() && a.paused(), "Real structural preparation holds the existing clock");
    int before = spatial.workDiagnostics().get("materialized").getAsInt();
    int environmentBefore = a.environment(h.getLevel()).activeCount();
    long units = a.clock.units();
    spatial.tick();
    h.assertTrue(spatial.workDiagnostics().get("materialized").getAsInt() == before
        && a.environment(h.getLevel()).activeCount() == environmentBefore,
        "Preparation can drain existing dirty cells but cannot create a moving background work frontier");
    h.assertTrue(a.clock.units() == units, "Preparation never advances biological time");
    Reef327GameTests.done(h, a);
  }

  private static ActionExecution.State lifecycle(DecisionAgent animal) {
    return animal.decisionState().brain.execution().orElseThrow().state();
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void allIndividualBodyTypesShareOneLifecycleAndKeepItsPaidCycleOnReload(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var bodies = new ArrayList<Entity>();
    var at = Coordinated019GameTests.center(a);
    for (var m : ShoreMorph.values())
      bodies.add(Coordinated019GameTests.creature(h, a, m, at));
    for (var m : FaunaMorph.values()) {
      var body = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      body.ecosystemId = a.id; body.setPos(at); body.setNoAi(true);
      h.getLevel().addFreshEntity(body); a.participants.register(body); bodies.add(body);
    }
    for (var m : CnidarianMorph.values()) {
      var body = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      body.setPos(at); body.initialize(a, m, true);
      h.getLevel().addFreshEntity(body); a.participants.register(body); bodies.add(body);
    }
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id; gull.setPos(at); gull.setNoAi(true);
    h.getLevel().addFreshEntity(gull); a.participants.register(gull); bodies.add(gull);
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(at); sponge.initializeManual(a);
    h.getLevel().addFreshEntity(sponge); a.participants.register(sponge); bodies.add(sponge);
    h.assertTrue(bodies.size() == 33, "All 33 registered individual body types are present");
    for (var body : bodies) {
      var animal = (DecisionAgent) body;
      var state = animal.decisionState();
      long now = (long) animal.ecologicalTime();
      state.commitment = new UtilityEngine.Commitment("FEED", TargetKey.parse(""), now, 7);
      var calls = new AtomicInteger();
      for (int i = 0; i < 2; i++) {
        if (animal instanceof BiologicalOrganism biological)
          AnimalBehavior.pulse(body, biological, null, .25, calls::incrementAndGet,
              why -> h.fail("Physical adapter rejected " + animal.morph().id() + ": " + why));
        else state.brain.pulse(body.getUUID(), now, 0, () -> "READY", calls::incrementAndGet,
            () -> false, why -> h.fail(why));
      }
      h.assertTrue(calls.get() == 1 && lifecycle(animal) == ActionExecution.State.RUNNING,
          "One common lifecycle/motor for " + animal.morph().id());
      var copy = body.getType().create(h.getLevel());
      copy.load(body.saveWithoutId(new CompoundTag()));
      var restored = (DecisionAgent) copy;
      h.assertTrue(restored.decisionState().commitment.id() == 7,
          "Identity survives the actual body NBT " + animal.morph().id());
      restored.decisionState().brain.pulse(copy.getUUID(), now, 0, () -> "READY", calls::incrementAndGet,
          () -> false, why -> h.fail(why));
      h.assertTrue(calls.get() == 1, "Reload cannot replay the same paid cycle " + animal.morph().id());
      body.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void shellSceneSuspendsTheTaskAndKeepsOneRealTransferAfterReload(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var body = Coordinated019GameTests.creature(h, a, ShoreMorph.HERMIT_CRAB, Coordinated019GameTests.center(a));
    var old = Coordinated019GameTests.shell(h, a, body.position()); old.attach(body);
    var next = Coordinated019GameTests.shell(h, a, body.position().add(0, 0, 1));
    var state = body.decisionState();
    state.commitment = new UtilityEngine.Commitment("SHELL_SEARCH", new TargetKey.EntityTarget(next.getUUID()), 0, 1);
    var calls = new AtomicInteger();
    AnimalBehavior.pulse(body, body, null, .25, calls::incrementAndGet, why -> h.fail(why));
    h.assertTrue(CoordinatedScene.begin(CoordinatedScene.Kind.HERMIT_EXCHANGE, body, next, next), "Real scene starts");
    h.assertTrue(lifecycle(body) == ActionExecution.State.SUSPENDED, "Scene takes ownership of the body motor");
    AnimalBehavior.pulse(body, body, null, .25, calls::incrementAndGet, why -> h.fail(why));
    h.assertTrue(calls.get() == 1, "Suspended task does not compete with the scene");
    Coordinated019GameTests.run(body, 600);
    h.assertTrue(!body.scene().active() && next.getUUID().equals(body.shellId)
        && body.getUUID().equals(next.owner) && old.owner == null, "Exactly one real shell transfer");
    h.assertTrue(lifecycle(body) == ActionExecution.State.ABORTED, "Ended scene requires fresh selection");
    var copy = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    copy.load(body.saveWithoutId(new CompoundTag()));
    h.assertTrue(!copy.scene().active() && next.getUUID().equals(copy.shellId), "Paid transfer survives, choreography does not replay");
    body.discard(); old.discard(); next.discard(); Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void respiratoryUrgencyReleasesBothSceneActorsWithoutTrainingAFalseRouteFailure(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var first = Coordinated019GameTests.whale(h, a, Coordinated019GameTests.center(a));
    var second = Coordinated019GameTests.whale(h, a, first.position().add(1, 0, 0));
    for (var body : List.of(first, second)) {
      var s = body.decisionState();
      s.commitment = new UtilityEngine.Commitment("SOCIAL", TargetKey.parse(""), 0, 1);
      AnimalBehavior.pulse(body, body, null, .25, () -> {}, why -> h.fail(why));
    }
    h.assertTrue(CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_TOUCH, first, second, null), "Real whale contact starts");
    h.assertTrue(lifecycle(first) == ActionExecution.State.SUSPENDED && lifecycle(second) == ActionExecution.State.SUSPENDED,
        "Both individual tasks release motor ownership");
    Reef327GameTests.field(first, "air", 0.0);
    first.scene().tick(first, 1);
    h.assertTrue(!first.scene().active() && !second.scene().active(), "Real respiratory urgency interrupts both scene roles");
    for (var body : List.of(first, second))
      h.assertTrue(body.decisionState().failures.entries().isEmpty(), "Urgency is not a fabricated route failure");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void suspendedSpongeCannotPayForAnotherMealAndAValidatedNewCycleCan(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var body = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    body.setPos(Coordinated019GameTests.center(a)); body.initializeManual(a);
    h.getLevel().addFreshEntity(body); a.participants.register(body);
    var cell = Reef327GameTests.cell(h, a, body); cell.detritus = 10;
    body.cycleStats(900, 900, 700); body.cycle.metabolism.reserve = 0;
    body.cycle.tick(body, h.getLevel(), a, 20);
    double paid = body.cycle.detritusConsumed;
    h.assertTrue(paid > 0 && body.cycle.decisions.commitment.action().equals("FEED"), "Real permitted diet pays a first meal");
    h.assertTrue(body.decisionState().brain.suspend((long) body.ecologicalTime(), "temporary task pause"), "Feeding is suspended");
    body.cycle.tick(body, h.getLevel(), a, 20);
    h.assertTrue(body.cycle.detritusConsumed == paid, "No second finite meal outside the paused motor");
    var clock = (SimulationTime) Prerelease01GameTests.get(body, "simulationTime");
    for (int i = 0; i < 20; i++) clock.advance(2);
    h.assertTrue(body.decisionState().brain.resume((long) body.ecologicalTime(), () -> cell.aquatic && cell.detritus > 0),
        "A fresh physical resource check permits the next elapsed cycle");
    body.cycle.tick(body, h.getLevel(), a, 20);
    h.assertTrue(body.cycle.detritusConsumed > paid, "A later valid cycle still pays the ordinary real diet");
    body.discard(); Reef327GameTests.done(h, a);
  }
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void outsideAnchorPhysicalRecoveryUsesOneArbiterAndOnePaidPulse(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var body = Movement019GameTests.fauna(h, a, FaunaMorph.SEA_CUCUMBER,
        net.minecraft.world.phys.Vec3.atBottomCenterOf(a.pos).add(0, .05, 0));
    body.ecosystemId = null;
    Reef327GameTests.field(body, "energy", .1);
    try {
      var method = MetabolicBody.class.getDeclaredMethod("localBehavior", EcosystemData.Anchor.class, double.class);
      method.setAccessible(true);
      method.invoke(body, null, 40.);
      method.invoke(body, null, 40.);
    } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    h.assertTrue(Math.abs(body.energyScore() - .12) < 1e-10,
        "Two dispatches in one physical cycle cannot pay recovery twice");
    h.assertTrue(body.biologicalDecision().chosen() != null
        && body.biologicalDecision().chosen().trace().get("selectionAuthority").getAsString()
            .equals("BrainPipeline/ActionArbiter"), "Outside fallback has the common selection authority");
    h.assertTrue(body.decisionState().brain.pulses == 1,
        "Outside fallback uses the common one-pulse execution lifecycle");
    Movement019GameTests.done(h, a);
  }
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void everyRegisteredEntityHasAnExplicitDecisionOrPassiveLifecycleOwner(GameTestHelper h) {
    var agents = new HashSet<net.minecraft.world.entity.EntityType<?>>();
    for (var entry : ShoreContent.CREATURES.values()) agents.add(entry.get());
    for (var entry : ShoreContent.FAUNA.values()) agents.add(entry.get());
    agents.addAll(Set.of(ShoreContent.CNIDARIAN.get(), ShoreContent.BORING_SPONGE.get(),
        ShoreContent.GULL.get(), ShoreContent.REEF_SYMBIONT.get()));
    var passive = Set.<net.minecraft.world.entity.EntityType<?>>of(
        ShoreContent.SHELL.get(), ShoreContent.CARCASS.get(), ShoreContent.GULL_NEST.get(),
        ShoreContent.GASTROPOD_EGG_MASS.get(), ShoreContent.HERMIT_EGG_CLUTCH.get(),
        ShoreContent.CHONKY_EGG_CLUTCH.get(), ShoreContent.FAUNA_LARVA.get());
    var observed = new HashSet<net.minecraft.world.entity.EntityType<?>>();
    for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
      var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
      if (!id.getNamespace().equals("taremon_shores")) continue;
      h.assertTrue(agents.contains(type) || passive.contains(type),
          "New runtime type requires an explicit AI or passive lifecycle coverage entry: " + id);
      Entity body = type.create(h.getLevel());
      h.assertTrue(body != null, "Registered body can be instantiated: " + id);
      h.assertTrue(agents.contains(type) == (body instanceof DecisionAgent),
          "Runtime decision ownership matches the registered family: " + id);
      if (body instanceof BiologicalOrganism organism)
        h.assertTrue(BrainProfiles.of(organism.morph()).morphId().equals(organism.morph().id()),
            "Actual organism resolves its canonical profile: " + id);
      System.out.println("TRIBRAIN_RUNTIME_COVERAGE " + id + " "
          + (agents.contains(type) ? "COMMON_DECISION_OWNER" : "PASSIVE_LIFECYCLE_NO_SELECTOR"));
      observed.add(type);
    }
    var expected = new HashSet<>(agents); expected.addAll(passive);
    h.assertTrue(observed.equals(expected), "Runtime registry and coverage catalogue agree in both directions");
    h.succeed();
  }
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void attachingShellEstablishesCanonicalPoseBeforeTheFirstEntityTick(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var owner = Coordinated019GameTests.creature(h, a, ShoreMorph.TURBAN_SNAIL,
        Coordinated019GameTests.center(a));
    owner.setYRot(37);
    var shell = Coordinated019GameTests.shell(h, a, owner.position().add(2, 1, 0));
    shell.setDeltaMovement(.1, -.2, .3);
    shell.attach(owner);
    var expected = owner.position().add(0,
        com.taremon.shores.ecology.MorphFit.of(owner.morph()).shellAttachY(), 0);
    h.assertTrue(shell.position().distanceToSqr(expected) < 1e-18
        && shell.getYRot() == owner.getYRot() && shell.getDeltaMovement().lengthSqr() == 0,
        "An accepted attachment immediately has the canonical follow pose, even before entity lookup is published");
    h.assertTrue(shell.getBoundingBox().equals(shell.boundsAt(expected, owner.getYRot()))
        && owner.getUUID().equals(shell.owner) && shell.getUUID().equals(owner.shellId),
        "Native bounds and both ownership identities agree at the attachment boundary");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void rejectedShellManipulationHasNoPartialPhysicalOrEnergyEffects(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var shrimp = Coordinated019GameTests.creature(h, a, ShoreMorph.CHONKY_SHRIMP, at);
    var owner = Coordinated019GameTests.creature(h, a, ShoreMorph.TURBAN_SNAIL, at.add(0, 0, 1));
    var shell = Coordinated019GameTests.shell(h, a, owner.position()); shell.attach(owner);
    shrimp.energy = 900;
    a.simulationRate(0);
    var target = shrimp.position().add(SceneMotion.shellOffset(.5, net.minecraft.world.phys.Vec3.ZERO, 0));
    h.getLevel().setBlock(net.minecraft.core.BlockPos.containing(target),
        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
    var shellBefore = shell.position(); var ownerBefore = owner.position();
    h.assertTrue(!shrimp.sceneManipulate(shell, owner, .5, net.minecraft.world.phys.Vec3.ZERO, 0),
        "A genuinely obstructed prop/occupant pair rejects manipulation");
    h.assertTrue(shell.position().equals(shellBefore) && owner.position().equals(ownerBefore)
        && shrimp.energy == 900 && owner.getUUID().equals(shell.owner),
        "Rejected manipulation neither moves one half of the pair, spends energy nor changes ownership");
    Movement019GameTests.done(h, a);
  }
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void physiologicalDamageDoesNotConsumeTheFollowingRealMotorPulse(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var body = ShoreContent.FAUNA.get(FaunaMorph.SEA_CUCUMBER).get().create(h.getLevel());
    body.ecosystemId = a.id;
    body.geneticState().set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    body.setNoAi(true);
    body.setPos(Coordinated019GameTests.center(a).add(0, .1, 0));
    for (int n = 0; n < 200; n++) {
      var id = new UUID(12345, n);
      if (com.taremon.anchorlib.time.SimulationWorkGate.maintenance(h.getLevel().getGameTime(), id, 20)) {
        body.setUUID(id); break;
      }
    }
    h.getLevel().addFreshEntity(body); a.participants.register(body);
    Feeding019GameTests.warm(h, a, body);
    Reef327GameTests.field(body, "energy", .05);
    Reef327GameTests.field(body, "hunger", .2);
    body.metabolism.reserve = 0;
    double interval = AnimalPhysiology.day(a) * AnimalPhysiology.of(FaunaMorph.SEA_CUCUMBER.name()).depletedDays()
        * body.geneticState().profile().resilience();
    Reef327GameTests.field(body, "starvationTicks", interval - .5);
    float health = body.getHealth();
    a.clock.restore(2, 0); a.clock.advance(h.getLevel().getGameTime() + 1, true);
    body.tick();
    h.assertTrue(body.isAlive() && body.getHealth() < health, "The existing physiological damage actually occurred");
    h.assertTrue(body.biologicalAction().equals("REST") && body.energyScore() > .05,
        "Damage does not consume the zero-duration pulse and starve the actual recovery motor: "
            + body.inspectFields());
    h.assertTrue(body.decisionState().brain.pulses == 1,
        "One real timed motor pulse follows this physiology update");
    Reef327GameTests.done(h, a);
  }
}

