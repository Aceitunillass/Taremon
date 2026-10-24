package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_adaptive040_qa")
@PrefixGameTestTemplate(false)
public class Adaptive040GameTests {
  private static Object invoke(MetabolicBody e, String name, Class<?>[] types, Object... args) {
    try {
      var m = MetabolicBody.class.getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_adaptive040_qa", timeoutTicks = 60)
  public static void hungryFaunaAbandonsExplorationAndActuallyAssimilatesFood(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    for (var morph :
        List.of(FaunaMorph.SEA_CUCUMBER, FaunaMorph.FORAGER_FISH, FaunaMorph.DEEP_HAGFISH)) {
      var e = Fauna19GameTests.create(h, a, morph);
      var c = Fauna19GameTests.cell(h, a, e);
      e.geneticState().set(Genome17.baseline());
      e.metabolism.reserve = 0;
      Fauna19GameTests.field(e, "hunger", .7);
      Fauna19GameTests.field(e, "energy", .8);
      Fauna19GameTests.field(e, "supports", List.of(e.position().add(1, 0, 0)));
      Fauna19GameTests.field(e, "swimPoints", List.of(e.position().add(1, 0, 0)));
      Fauna19GameTests.field(e, "action", "EXPLORE");
      e.decisionState().commitment =
          new UtilityEngine.Commitment("EXPLORE", TargetKey.parse(""), -1000, 1);
      e.decisionState().continuationHealth = e.healthScore();
      invoke(e, "choose", new Class[] {EcosystemData.Anchor.class}, a);
      h.assertTrue(
          e.biologicalDecision().chosen() != null
              && e.biologicalDecision().chosen().candidate().need() == Genome17.Primary.RESOURCE,
          "Real hunger must win over continued exploration: "
              + morph
              + " decision="
              + e.biologicalDecision().debug());
      double mass = c.mass(), hunger = e.hungerScore();
      for (int i = 0; i < 4; i++)
        invoke(e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 40.0);
      h.assertTrue(
          e.hungerScore() < hunger && e.metabolism.reserve > 0 && c.mass() < mass,
          "Chosen action must actually consume and assimilate finite food: " + morph);
      e.discard();
    }
    Fauna19GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_adaptive040_qa", timeoutTicks = 40)
  public static void noPhysicalRouteIsRejectedBeforeCommittingAnAction(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = Fauna19GameTests.create(h, a, FaunaMorph.SEA_CUCUMBER);
    var c =
        new NormalizedUtility.Candidate(
            "EXPLORE", "", Genome17.Primary.ENVIRONMENT, 1, 1, 0, 0, 0, 0, 0, true, "");
    var result =
        invoke(
            e,
            "preflight",
            new Class[] {NormalizedUtility.Candidate.class, EcosystemData.Anchor.class},
            c,
            a);
    h.assertTrue(
        "NO_ROUTE".equals(result), "No empty route may masquerade as executable exploration");
    Fauna19GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_adaptive040_qa", timeoutTicks = 500)
  public static void sustainedPopulationCountsCannotOrderAnAnchorDeath(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var data = EcosystemData.get(h.getLevel());
    var animals = new ArrayList<ArticulatedBody>();
    for (int i = 0; i < 26; i++) {
      var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(Vec3.atCenterOf(a.pos));
      e.setNoAi(true);
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      data.loaded.put(e.getUUID(), e);
      animals.add(e);
    }
    a.simulationRate(2);
    for (int n = 0; n < 20 && a.paused(); n++)
      StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    h.succeedWhen(
        () -> {
          h.assertTrue(!a.structure().preparing(), "Wait for the actual terrain preparation");
          a.clock.restore(2, 20000);
          a.criticalSince.put(ShoreGuilds.BIVALVE, 0L);
          a.lastDecline.put(ShoreGuilds.BIVALVE, 0L);
          a.members.clear();
          a.members.addAll(animals);
          a.counts.put(ShoreGuilds.BIVALVE, 26);
          data.tick(h.getLevel());
          h.assertTrue(
              animals.stream().allMatch(e -> e.isAlive() && !e.declining()),
              "An Anchor cannot schedule density-based decline or death");
          for (var e : animals) e.discard();
          data.remove(h.getLevel(), a.pos);
        });
  }
}
