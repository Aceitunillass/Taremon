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
}
