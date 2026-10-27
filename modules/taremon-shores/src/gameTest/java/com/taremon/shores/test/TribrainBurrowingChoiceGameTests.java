package com.taremon.shores.test;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

/** Physical controls for the old deterministic EMERGE assertion; that assertion stays intact. */
@GameTestHolder("taremon_tribrain_qa")
@PrefixGameTestTemplate(false)
public final class TribrainBurrowingChoiceGameTests {
  private record Fixture(EcosystemData.Anchor anchor, ForagingBody animal, CellResources cell) {}

  private static Fixture fixture(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var center = Coordinated019GameTests.center(a).add(0, .1, 0);
    var hag = Coordinated019GameTests.expansion(h, a, FaunaMorph.HAGFISH, center);
    // Isolate food availability from independently randomized inherited start thresholds.
    hag.genetics.set(Genome17.baseline());
    var food = Coordinated019GameTests.expansion(h, a, FaunaMorph.ZOOID_KRILL, center.add(0, 1, 0));
    Feeding019GameTests.warm(h, a, hag);
    for (int z = -2; z <= 2; z++)
      h.getLevel().setBlock(a.pos.offset(0, 0, z), Blocks.SAND.defaultBlockState(), 2);
    Reef327GameTests.field(hag, "burrow", 2);
    Reef327GameTests.field(hag, "foodTarget", food);
    return new Fixture(a, hag, (CellResources) Prerelease01GameTests.get(hag, "cell"));
  }

  @GameTest(template = "empty", templateNamespace = "taremon_save6_qa", timeoutTicks = 40)
  public static void buriedLocalForagingActuallyPaysFiniteFoodWithoutAnEmergenceCommand(GameTestHelper h) {
    var f = fixture(h);
    // Isolate paid local intake. Competition with a perceived external meal is tested below.
    Reef327GameTests.field(f.animal(), "foodTarget", null);
    Feeding019GameTests.choose(h, f.anchor(), f.animal());
    h.assertTrue(f.animal().biologicalAction().equals("FORAGE"),
        "The current negotiated decision selects the real local meal");
    double before = f.cell().detritus, hunger = f.animal().hungerScore();
    double reserve = f.animal().metabolism.reserve;
    Reef327GameTests.call(f.animal(), "execute",
        new Class[] {EcosystemData.Anchor.class, double.class}, f.anchor(), 40.);
    h.assertTrue(f.cell().detritus < before && f.cell().detritus >= 0,
        "The real motor debits a finite authorized food pool");
    h.assertTrue(f.animal().hungerScore() < hunger && f.animal().metabolism.reserve > reserve,
        "The paid food reaches the existing hunger and reserve accounting");
    h.assertTrue(((Number) Prerelease01GameTests.get(f.animal(), "burrow")).intValue() == 2,
        "The existing local food motor works while buried, without a second movement motor");
    Reef327GameTests.done(h, f.anchor());
  }

  @GameTest(template = "empty", templateNamespace = "taremon_save6_qa", timeoutTicks = 40)
  public static void observedExternalMealMakesEmergenceARealNegotiableNutritionStep(GameTestHelper h) {
    var f = fixture(h);
    double foodBefore = f.cell().detritus, reserveBefore = f.animal().metabolism.reserve;
    Feeding019GameTests.choose(h, f.anchor(), f.animal());
    var emerge = f.animal().biologicalDecision().evaluations().stream()
        .filter(e -> e.candidate().action().equals("EMERGE")).findFirst().orElseThrow();
    h.assertTrue(emerge.eligible() && !emerge.candidate().hardInterrupt(),
        "Emergence remains available as a negotiable alternative; no fake emergency");
    h.assertTrue(f.animal().biologicalAction().equals("EMERGE"),
        "The first physical step toward a known meal competes as nutrition rather than unrelated safety");
    h.assertTrue(f.cell().detritus == foodBefore && f.animal().metabolism.reserve == reserveBefore,
        "Planning the exit neither fabricates intake nor spends physiology a second time");
    Reef327GameTests.done(h, f.anchor());
  }

  @GameTest(template = "empty", templateNamespace = "taremon_save6_qa", timeoutTicks = 40)
  public static void buriedHungryAnimalEmergesForObservedPreyWhenLocalFoodIsUnavailable(GameTestHelper h) {
    var f = fixture(h);
    f.cell().detritus = 0;
    f.cell().zoo = 0;
    f.cell().phyto = 0;
    Feeding019GameTests.choose(h, f.anchor(), f.animal());
    h.assertTrue(f.animal().biologicalAction().equals("EMERGE"),
        "The perceived live meal motivates an available exit when local intake cannot pay: "
            + f.animal().biologicalDecision().debug());
    Reef327GameTests.call(f.animal(), "execute",
        new Class[] {EcosystemData.Anchor.class, double.class}, f.anchor(), 1.);
    for (int i = 0; i < 100; i++)
      Reef327GameTests.call(f.animal(), "steer", new Class[] {double.class}, 1.);
    h.assertTrue(((Number) Prerelease01GameTests.get(f.animal(), "burrow")).intValue() == 0,
        "The selected exit actually completes through the existing physical motor");
    h.assertTrue(f.cell().detritus == 0, "An unavailable local meal cannot be fabricated");
    Reef327GameTests.done(h, f.anchor());
  }
  @GameTest(template = "empty", templateNamespace = "taremon_save6_qa", timeoutTicks = 40)
  public static void paidSlimeHandsBurialToTheFollowingMotorPeriodWithoutDoubleExecution(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        for (int y = -3; y <= -1; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.SAND.defaultBlockState(), 2);
    var animal = Coordinated019GameTests.expansion(h, a, FaunaMorph.HAGFISH,
        net.minecraft.world.phys.Vec3.atBottomCenterOf(a.pos).add(0, .015, 0));
    animal.genetics.set(Genome17.baseline());
    Feeding019GameTests.warm(h, a, animal);
    var cell = (CellResources) Prerelease01GameTests.get(animal, "cell");
    TerrainFixture.resumeWhenReady(h, a, 2, () -> {
    double reserve = animal.metabolism.reserve, detritus = cell.detritus;
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var attacker = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
    attacker.setPos(animal.position().add(0, 0, 1));
    animal.hurt(animal.damageSources().mobAttack(attacker), .5f);
    h.assertTrue(Math.abs(animal.metabolism.reserve - (reserve - .03)) < 1e-12
            && Math.abs(cell.detritus - (detritus + .03)) < 1e-12,
        "One real slime defense transfers its paid reserve once");
    h.assertTrue(animal.biologicalAction().equals("BURROW_ENTER")
            && ((Number) Prerelease01GameTests.get(animal, "burrow")).intValue() == 0,
        "The replacement is accepted while the paid defense still owns this motor period");
    long pulses = animal.decisionState().brain.pulses;
    ExecutionFixture.advance(animal, 1);
    Reef327GameTests.call(animal, "runBehavior",
        new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
    h.assertTrue(((Number) Prerelease01GameTests.get(animal, "burrow")).intValue() == 1
            && animal.decisionState().brain.pulses == pulses + 1,
        "The following common motor period physically starts the selected burial");
    Reef327GameTests.call(animal, "runBehavior",
        new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
    h.assertTrue(animal.decisionState().brain.pulses == pulses + 1
            && Math.abs(cell.detritus - (detritus + .03)) < 1e-12,
        "A duplicate period cannot replay either motor or slime payment");
    Reef327GameTests.done(h, a);
    });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_save6_qa", timeoutTicks = 40)
  public static void activeBurrowTransitionUsesTheScopedArbiterWithoutPayingDuringSelection(GameTestHelper h) {
    var f = fixture(h);
    Reef327GameTests.field(f.animal(), "burrow", 1);
    Reef327GameTests.field(f.animal(), "undergroundGoal", f.animal().position().add(0, -.2, 0));
    double reserve = f.animal().metabolism.reserve, mass = f.cell().mass();
    Feeding019GameTests.choose(h, f.anchor(), f.animal());
    var chosen = f.animal().biologicalDecision().chosen();
    h.assertTrue(chosen != null && chosen.candidate().action().equals("BURROW_ENTER"),
        "Active finite physical transition is proposed rather than assigned outside selection");
    h.assertTrue(chosen.trace().get("selectionAuthority").getAsString().equals("BrainPipeline/ActionArbiter"),
        "Physical continuation shares the common arbitration authority");
    h.assertTrue(reserve == f.animal().metabolism.reserve && mass == f.cell().mass(),
        "Planning a continuation does not execute a second physical effect");
    Reef327GameTests.done(h, f.anchor());
  }
}

