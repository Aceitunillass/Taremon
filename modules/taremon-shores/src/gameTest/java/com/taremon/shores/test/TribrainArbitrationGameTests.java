package com.taremon.shores.test;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_tribrain_qa")
@PrefixGameTestTemplate(false)
public final class TribrainArbitrationGameTests {
  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void currentVisibleDangerDoesNotDecayBeforeItsSensorFrameExpires(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var actor = Coordinated019GameTests.creature(h, a, ShoreMorph.CLAM, at);
    var danger = Coordinated019GameTests.creature(h, a, ShoreMorph.MUREX, at.add(0, 0, 1));
    actor.setYRot(0);
    h.assertTrue(AnimalPerception.sees(actor, danger, 8), "Actual danger is currently visible");
    long now = actor.simulationNow();
    Reef327GameTests.field(actor, "entitySenseAt", now + 40);
    Reef327GameTests.field(actor, "sensorPeriods", 1.0);
    Reef327GameTests.field(actor, "threatLevel", .201);
    Reef327GameTests.field(actor, "perceivedThreats", List.of(new PsychologyAwareness.PerceivedThreat(danger, .201)));
    Reef327GameTests.call(actor, "tickThreatMemory", new Class<?>[0]);
    h.assertTrue(actor.threatScore() >= com.taremon.shores.ecology.TestBalance.THREAT_EXIT,
        "A fresh continuous observation cannot disappear across the unchanged refuge exit threshold");
    ((com.taremon.anchorlib.time.SimulationTime) Prerelease01GameTests.get(actor, "simulationTime"))
        .restore((now + 41) * 2);
    Reef327GameTests.call(actor, "tickThreatMemory", new Class<?>[0]);
    h.assertTrue(actor.threatScore() < com.taremon.shores.ecology.TestBalance.THREAT_EXIT,
        "An expired frame still permits the original genetic memory decay");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void publishingTheReceptivePosePreservesTheAcceptedRecipientCommitment(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var recipient = Coordinated019GameTests.creature(h, a, ShoreMorph.TURBAN_SNAIL, at);
    var suitor = Coordinated019GameTests.creature(h, a, ShoreMorph.TURBAN_SNAIL, at.add(0, 0, .2));
    var proposals = List.of(new NormalizedUtility.Candidate("RECEPTIVE", suitor.getUUID().toString(),
        Genome17.Primary.REPRODUCTION, 1, 1, 0, 0, 0, 0, 0, true, "consenting physical partner"));
    var registry = TribrainArbitrationGameTests.<List<NormalizedUtility.Candidate>>registry(recipient, "intentRegistry");
    var decision = registry.decide(recipient, proposals);
    double reserve = recipient.metabolism.reserve;
    var accepted = registry.execute(recipient, decision, c -> "READY", c -> {
      Reef327GameTests.field(recipient, "utilityIntent", c.action());
      recipient.setState("RECEPTIVE", "courtship", "Publish the selected recipient's actual pose");
      return true;
    });
    h.assertTrue(accepted != null && recipient.biologicalIntent().equals("RECEPTIVE")
        && recipient.decisionState().commitment.target().encoded().equals(suitor.getUUID().toString()),
        "Publishing a physical pose cannot cancel or relabel the arbiter's accepted recipient action");
    h.assertTrue(recipient.metabolism.reserve == reserve && !recipient.reproduction.fertilized,
        "Acceptance alone cannot pay or complete physical fertilization");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void lateSpawnedAnimalQueriesItsPersistedHabitatMemoryInTheRecordedAgeDomain(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var remembered = at.add(2, 0, 0);
    var actor = Coordinated019GameTests.creature(h, a, ShoreMorph.MUREX, remembered);
    actor.energy = 900;
    ((com.taremon.anchorlib.time.SimulationTime) Prerelease01GameTests.get(actor, "simulationTime"))
        .restore(20000);
    var memory = (HabitatMemory) Prerelease01GameTests.get(actor, "habitatMemory");
    long key = a.grid(h.getLevel().dimension().location().toString())
        .cellAt(remembered.x, remembered.y, remembered.z);
    memory.observe(key, .95, 1, actor.age, actor.position());
    actor.setPos(at);
    String target = "block:" + net.minecraft.core.BlockPos.containing(remembered).asLong();
    for (int reload = 0; reload < 2; reload++) {
      var candidates = (List<?>) Reef327GameTests.call(actor, "senseOpportunities",
          new Class<?>[] {EcosystemData.Anchor.class, long.class}, a, actor.simulationNow());
      h.assertTrue(candidates.stream().map(NormalizedUtility.Candidate.class::cast)
              .anyMatch(c -> c.action().equals("HABITAT") && c.target().equals(target) && c.allowed()),
          "A recently occupied place remains actionable after a late world spawn and NBT reload");
      actor.load(actor.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void competingVisibleThreatsRetainTheIncumbentUntilARealChallengerExceedsItsMargin(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Coordinated019GameTests.center(a);
    var actor = Coordinated019GameTests.creature(h, a, ShoreMorph.HERMIT_CRAB, at);
    var first = Coordinated019GameTests.creature(h, a, ShoreMorph.MUREX, at.add(1, 0, 0));
    var second = Coordinated019GameTests.creature(h, a, ShoreMorph.MUREX, at.add(-1, 0, 0));
    actor.hunger = 100; actor.energy = 900; actor.happiness = 1000;
    // Supply one captured sensor frame; exercise the real providers, arbiter and executor.
    Reef327GameTests.field(actor, "entitySenseAt", Long.MAX_VALUE);
    Reef327GameTests.field(actor, "threatLevel", .55);
    Reef327GameTests.field(actor, "perceivedThreats", List.of(
        new PsychologyAwareness.PerceivedThreat(first, .55),
        new PsychologyAwareness.PerceivedThreat(second, .54)));
    long now = (long) actor.ecologicalTime();
    Reef327GameTests.call(actor, "utilityAct", new Class<?>[] {EcosystemData.Anchor.class, long.class}, a, now);
    h.assertTrue(actor.biologicalIntent().equals("SAFE")
        && actor.biologicalTarget().equals(first.getUUID().toString()), "Initial threat is selected by the shared arbiter");
    Reef327GameTests.field(actor, "perceivedThreats", List.of(
        new PsychologyAwareness.PerceivedThreat(second, .55),
        new PsychologyAwareness.PerceivedThreat(first, .54)));
    ((com.taremon.anchorlib.time.SimulationTime) Prerelease01GameTests.get(actor, "simulationTime"))
        .restore((now + 40) * 2);
    Reef327GameTests.call(actor, "utilityAct", new Class<?>[] {EcosystemData.Anchor.class, long.class}, a, now + 40);
    h.assertTrue(actor.biologicalTarget().equals(first.getUUID().toString()),
        "Both visible alternatives survive sensing; a small reordered fear delta cannot replace the incumbent");
    Reef327GameTests.field(actor, "perceivedThreats", List.of(
        new PsychologyAwareness.PerceivedThreat(first, .20),
        new PsychologyAwareness.PerceivedThreat(second, .95)));
    ((com.taremon.anchorlib.time.SimulationTime) Prerelease01GameTests.get(actor, "simulationTime"))
        .restore((now + 80) * 2);
    Reef327GameTests.call(actor, "utilityAct", new Class<?>[] {EcosystemData.Anchor.class, long.class}, a, now + 80);
    h.assertTrue(actor.biologicalTarget().equals(second.getUUID().toString()),
        "A materially stronger perceived danger can still replace the incumbent without changing genetic margins");
    actor.load(actor.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    h.assertTrue(((List<?>) Prerelease01GameTests.get(actor, "perceivedThreats")).isEmpty(),
        "Reload retains persistent threat memory but invalidates entity-reference sensor frames");
    Reef327GameTests.done(h, a);
  }

  @SuppressWarnings("unchecked")
  private static <T> IntentRegistry<T> registry(Object owner, String field) {
    return (IntentRegistry<T>) Prerelease01GameTests.get(owner, field);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=60)
  public static void allIndividualTypesUseTheirConfiguredRealRegistryAndTheCommonArbiter(GameTestHelper h) {
    var a = Reef327GameTests.arena(h); var at = Coordinated019GameTests.center(a);
    var bodies = new ArrayList<Entity>();
    for (var m : ShoreMorph.values()) bodies.add(Coordinated019GameTests.creature(h, a, m, at));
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
    h.assertTrue(bodies.size() == 32, "Every registered common-route individual type exists");
    var proposals = List.of(new NormalizedUtility.Candidate("REST", "", Genome17.Primary.ENERGY,
        1, 1, 0, 0, 0, 0, 0, true, ""));
    for (var body : bodies) {
      var organism = (BiologicalOrganism) body;
      double hunger = organism.hungerScore(), energy = organism.energyScore(), health = organism.healthScore();
      NormalizedUtility.Decision d;
      if (body instanceof ArticulatedBody)
        d = TribrainArbitrationGameTests.<List<NormalizedUtility.Candidate>>registry(body, "intentRegistry").decide(organism, proposals);
      else if (body instanceof FlightBody)
        d = TribrainArbitrationGameTests.<List<NormalizedUtility.Candidate>>registry(body, "intentRegistry").decide(organism, proposals);
      else if (body instanceof ModularBody cnidarian)
        d = TribrainArbitrationGameTests.<List<NormalizedUtility.Candidate>>registry(cnidarian.cycle, "intentRegistry").decide(organism, proposals);
      else d = TribrainArbitrationGameTests.<EcosystemData.Anchor>registry(body, "intents").decide(organism, a);
      h.assertTrue(!d.evaluations().isEmpty(), "Actual registry evaluated proposals for " + organism.morph().id());
      for (var e : d.evaluations()) {
        h.assertTrue(e.trace().get("selectionAuthority").getAsString().equals("BrainPipeline/ActionArbiter"),
            "The real configured registry resolves through the common arbiter for " + organism.morph().id());
        h.assertTrue(e.trace().get("dimension").getAsString().equals(h.getLevel().dimension().location().toString()),
            "Real dimension is captured");
      }
      h.assertTrue(hunger == organism.hungerScore() && energy == organism.energyScore() && health == organism.healthScore(),
          "Decision cannot pay physiology or execute a second motor for " + organism.morph().id());
      body.discard();
    }
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(at); sponge.initializeManual(a); h.getLevel().addFreshEntity(sponge); a.participants.register(sponge);
    var cell = Reef327GameTests.cell(h, a, sponge); cell.detritus = 10;
    sponge.cycleStats(900, 900, 700); sponge.cycle.metabolism.reserve = 0;
    sponge.cycle.tick(sponge, h.getLevel(), a, 20);
    h.assertTrue(sponge.cycle.detritusConsumed > 0 && sponge.cycle.decision.chosen() != null,
        "Sponge's real finite feeding cycle still pays");
    h.assertTrue(sponge.cycle.decision.chosen().trace().get("selectionAuthority").getAsString().equals("BrainPipeline/ActionArbiter"),
        "The 33rd individual type uses the same arbiter through its explicit custom sample");
    sponge.discard(); Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void whaleContextDistinguishesAscentPressureFromRealAirExhaustionWithoutSpendingAir(GameTestHelper h) {
    var a = Reef327GameTests.arena(h); var body = Coordinated019GameTests.whale(h, a, Coordinated019GameTests.center(a));
    var surface = (net.minecraft.world.phys.Vec3) Prerelease01GameTests.call(body, "findSurface",
        new Class<?>[]{EcosystemData.Anchor.class}, a);
    h.assertTrue(surface != null, "The fixture has a real loaded nearby atmospheric-air destination");
    Reef327GameTests.field(body, "surface", surface);
    Reef327GameTests.field(body, "air", .5);
    var normal = ShoreBrainContext.scope(body, body.decisionInputs());
    h.assertTrue(normal.physiology().emergency().isEmpty(), "An anticipatory ascent signal is not actual exhaustion");
    var reserve = normal.physiology().signals().stream().filter(s -> s.hazard() == InstinctSignals.Hazard.RESPIRATION).findFirst().orElseThrow();
    double expected = (.5 - .03) * AnimalPhysiology.day(a) * body.geneticState().profile().metabolism();
    h.assertTrue(Math.abs(reserve.timeToHarmTicks() - expected) < 1e-8, "Physical deadline uses the existing configured air capacity");
    Reef327GameTests.field(body, "air", .031);
    h.assertTrue(ShoreBrainContext.scope(body, body.decisionInputs()).physiology().emergency().isPresent(),
        "A reserve too small for the existing ascent budget is already critical before air reaches zero");
    Reef327GameTests.field(body, "air", 0.0);
    var exhausted = ShoreBrainContext.scope(body, body.decisionInputs());
    h.assertTrue(exhausted.physiology().emergency().orElseThrow().responseActions().equals(Set.of("SURFACE", "BREATHE")),
        "A real depleted reserve permits only atmospheric-air remedies");
    h.assertTrue(exhausted.physiology().emergency().orElseThrow().timeToHarmTicks() == 0,
        "Exhaustion deadline is immediate");
    h.assertTrue(((Number) Prerelease01GameTests.get(body, "air")).doubleValue() == 0,
        "Capturing a context never advances respiration");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template="empty", templateNamespace="taremon_coordinated019_qa", timeoutTicks=40)
  public static void realPlayerHitIsCapturedFromTheBodiesFiniteAttackWindowBeforeDeliberation(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var body = Coordinated019GameTests.expansion(h, a, FaunaMorph.FORAGER_FISH, Coordinated019GameTests.center(a));
    SurvivalMovementGameTests.attack(h, body);
    var context = ShoreBrainContext.scope(body, body.decisionInputs());
    var emergency = context.physiology().emergency().orElseThrow();
    h.assertTrue(emergency.hazard() == InstinctSignals.Hazard.DAMAGE
        && emergency.responseActions().contains("FLEE")
        && emergency.responseActions().contains("BURROW_ENTER")
        && !emergency.responseActions().contains("FORAGE"),
        "Actual player damage uses the existing finite body event rather than mob-only fear");
    body.discard();
    var hermit = Coordinated019GameTests.creature(h, a, ShoreMorph.HERMIT_CRAB, body.position().add(2, 0, 0));
    Reef327GameTests.field(hermit, "threatLevel", .9);
    Reef327GameTests.call(hermit, "utilityAct", new Class<?>[]{EcosystemData.Anchor.class, long.class},
        a, (long) hermit.ecologicalTime());
    var escape = hermit.biologicalDecision().evaluations().stream()
        .filter(e -> e.candidate().action().equals("SAFE")).findFirst().orElseThrow();
    h.assertTrue(!escape.candidate().allowed() && !escape.eligible(),
        "Abstract fear cannot advertise an executable escape without a real direction");
    var cover = Coordinated019GameTests.shell(h, a, hermit.position()); cover.attach(hermit);
    Reef327GameTests.call(hermit, "utilityAct", new Class<?>[]{EcosystemData.Anchor.class, long.class},
        a, (long) hermit.ecologicalTime());
    h.assertTrue(hermit.biologicalDecision().evaluations().stream()
        .anyMatch(e -> e.candidate().action().equals("SAFE") && e.candidate().allowed()),
        "Real cover permits a stationary safety response without an escape vector");
    h.assertTrue(hermit.biologicalDecision().evaluations().stream()
        .filter(e -> e.candidate().action().equals("SAFE"))
        .allMatch(e -> e.candidate().target().equals(cover.getUUID().toString())),
        "A stationary cover response targets its real shell, independently of threat identity");
    hermit.discard(); cover.discard();
    var cn = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    cn.setPos(Coordinated019GameTests.center(a)); cn.initialize(a, CnidarianMorph.JELLYFISH, true);
    h.getLevel().addFreshEntity(cn); a.participants.register(cn);
    var attacker = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
    h.assertTrue(cn.hurt(h.getLevel().damageSources().playerAttack(attacker), .1f), "Real cnidarian contact");
    var saved = cn.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy = ShoreContent.CNIDARIAN.get().create(h.getLevel()); copy.load(saved);
    h.assertTrue(ShoreBrainContext.scope(copy, copy.decisionInputs()).physiology().signals().stream()
        .anyMatch(s -> s.hazard() == InstinctSignals.Hazard.DAMAGE),
        "Contact evidence survives reload independently of animation or mob fields");
    saved.remove("ContactDamageUntil"); copy.load(saved);
    h.assertTrue(ShoreBrainContext.scope(copy, copy.decisionInputs()).physiology().signals().stream()
        .noneMatch(s -> s.hazard() == InstinctSignals.Hazard.DAMAGE),
        "An old save containing fear alone cannot fabricate physical contact");
    cn.discard(); Reef327GameTests.done(h, a);
  }
}

