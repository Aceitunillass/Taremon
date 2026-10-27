package com.taremon.shores.test;

import com.taremon.shores.fauna.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_ecological050_qa")
@PrefixGameTestTemplate(false)
public class Ecological050GameTests {
  private static Object invoke(MetabolicBody e, String name, Class<?>[] types, Object... args) {
    try {
      var m = MetabolicBody.class.getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void surfaceWhaleCanPlanAndMoveWithoutShrinkingItsBody(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.BLUE_WHALE, Vec3.atBottomCenterOf(a.pos).add(0, 2.93, 0));
    var original = e.getBoundingBox();
    h.assertTrue(
        !EcosystemWater.water(h.getLevel(), e.position().add(0, e.getBbHeight() - .0625, 0)),
        "Back is exposed above water");
    h.assertTrue(
        (boolean) invoke(e, "aquaticContact", new Class[] {}),
        "At least two native body columns contact water");
    var routes =
        (List<Vec3>)
            invoke(
                e,
                "waterRoutes",
                new Class[] {ServerLevel.class, EcosystemData.Anchor.class},
                h.getLevel(),
                a);
    h.assertTrue(!routes.isEmpty(), "Surface route is feasible");
    var at = e.position();
    Fauna19GameTests.field(e, "action", "EXPLORE");
    Fauna19GameTests.field(e, "destination", routes.getFirst());
    for (int i = 0; i < 12; i++) invoke(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(at.distanceTo(e.position()) > .1, "Real collision-constrained displacement");
    h.assertTrue(
        e.getBoundingBox().getYsize() == original.getYsize()
            && Math.abs(e.getBoundingBox().getXsize() * e.getBoundingBox().getZsize()) >= 12.4,
        "Native body retained");
    h.assertTrue(h.getLevel().noCollision(e, e.getBoundingBox()), "No rock penetration");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void dryWhaleCannotAcquireAquaticPropulsion(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.BLUE_WHALE, Vec3.atBottomCenterOf(a.pos).add(0, 4.1, 0));
    h.assertTrue(
        !(boolean) invoke(e, "aquaticContact", new Class[] {}), "Air is not water contact");
    var at = e.position();
    Fauna19GameTests.field(e, "action", "FLEE");
    Fauna19GameTests.field(e, "destination", at.add(2, 0, 0));
    invoke(e, "steer", new Class[] {double.class}, 2);
    h.assertTrue(e.position().equals(at), "No swimming in air");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void nonAirBreathingFishKeepsItsImmersedRouteRequirement(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.FORAGER_FISH, Vec3.atBottomCenterOf(a.pos).add(0, 2.9, 0));
    h.assertTrue(
        !(boolean)
            invoke(
                e,
                "validWater",
                new Class[] {ServerLevel.class, EcosystemData.Anchor.class, Vec3.class},
                h.getLevel(),
                a,
                e.position()),
        "Whale-specific contact rule must not leak to fish");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void fishInvestigationHabituatesTheContactedIndividualAndSurvivesReload(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = Movement019GameTests.fauna(h, a, FaunaMorph.FORAGER_FISH, Vec3.atBottomCenterOf(a.pos));
    var other =
        Movement019GameTests.fauna(h, a, FaunaMorph.SEA_CUCUMBER, e.position().add(.4, 0, 0));
    Fauna19GameTests.field(e, "action", "INVESTIGATE");
    Fauna19GameTests.field(e, "target", other.getUUID().toString());
    h.succeedWhen(
        () -> {
          h.assertTrue(
              h.getLevel().getEntity(other.getUUID()) != null,
              "Wait for actual loaded entity visibility: removed=" + other.isRemoved()
                  + " reason=" + other.getRemovalReason() + " ticks=" + other.tickCount
                  + " loaded=" + h.getLevel().hasChunkAt(other.blockPosition())
                  + " players=" + h.getLevel().players().size());
          Fauna19GameTests.field(e, "action", "INVESTIGATE");
          Fauna19GameTests.field(e, "target", other.getUUID().toString());
          e.decisionState().commitment =
              new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
                  "INVESTIGATE",
                  new com.taremon.anchorlib.ai.TargetKey.EntityTarget(other.getUUID()),
                  (long) e.ecologicalTime(),
                  1);
          invoke(e, "runBehavior", new Class[] {EcosystemData.Anchor.class, double.class}, a, 60.);
          h.assertTrue(
              e.decisionState().habituation.novelty(other.getUUID(), (long) e.ecologicalTime())
                  < .2,
              "Completed contact leaves specific memory: "
                  + e.biologicalIntent()
                  + " "
                  + e.movementDiagnostics());
          var tag = new net.minecraft.nbt.CompoundTag();
          e.decisionState().save(tag);
          var reloaded = new com.taremon.anchorlib.biology.ai.BiologicalDecisionState();
          reloaded.load(tag, "", "", (long) e.ecologicalTime());
          h.assertTrue(
              reloaded.habituation.novelty(other.getUUID(), (long) e.ecologicalTime()) < .2,
              "Save/load retains habituation");
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void locallyClearEndpointAcrossRockIsNotAReachableSwimmingRoute(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = Movement019GameTests.fauna(h, a, FaunaMorph.FORAGER_FISH, Vec3.atBottomCenterOf(a.pos));
    for (int z = -3; z <= 3; z++)
      for (int y = 0; y < 3; y++)
        h.getLevel()
            .setBlock(
                a.pos.offset(2, y, z),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                2);
    var far = e.position().add(4, 0, 0);
    h.assertTrue(
        h.getLevel().noCollision(e, e.getBoundingBox().move(far.subtract(e.position()))),
        "Destination alone fits");
    h.assertTrue(
        !OrganismObstacles.clear(e, far.subtract(e.position())), "Sweep detects intervening wall");
    var routes =
        (List<Vec3>)
            invoke(
                e,
                "waterRoutes",
                new Class[] {ServerLevel.class, EcosystemData.Anchor.class},
                h.getLevel(),
                a);
    h.assertTrue(
        routes.stream().allMatch(p -> OrganismObstacles.clear(e, p.subtract(e.position()))),
        "Every emitted route passes sweep");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 80)
  public static void differentAlgalFrondsShareSupportButDoNotBypassHardBodies(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    var spatial = a.spatial(h.getLevel());
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(a.pos.getX() + .5, a.pos.getY() + .1, a.pos.getZ() + .5);
    var in = spatial.request(key);
    h.assertTrue(in != null && !in.supports.isEmpty(), "Loaded rocky support");
    var support = in.supports.getFirst();
    var one = spatial.spawn(key, SessileOrganism.Kind.MACROALGAE, support);
    h.assertTrue(one != null, "First alga settles");
    one.algalMorph = AlgalMorph.FUCUS;
    var two = spatial.spawn(key, SessileOrganism.Kind.MACROALGAE, support);
    h.assertTrue(
        two != null && !one.id.equals(two.id) && one.support == two.support,
        "Two independent organisms on same support");
    two.algalMorph = AlgalMorph.PALMARIA;
    var box = SessileClearance.placement(a, support, SessileOrganism.Kind.MACROALGAE);
    h.assertTrue(SessileClearance.free(h.getLevel(), a, box, null, true), "Fronds can overlap");
    h.assertTrue(
        SessileClearance.free(h.getLevel(), a, box, null, false),
        "An attached body displaces flexible fronds; actual coral bodies still block below");
    var coral = a.biology.spawn(key, SessileOrganism.Kind.CORAL);
    coral.face = two.face;
    coral.x = two.x;
    coral.y = two.y;
    coral.z = two.z;
    coral.biomass = 4;
    h.assertTrue(
        !SessileClearance.free(h.getLevel(), a, box, null, true),
        "Algae cannot bypass coral bodies");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ecological050_qa", timeoutTicks = 60)
  public static void submergedWhaleOnTheFloorIsNotStrandedBecauseOfRockBelowItsFeet(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = Movement019GameTests.fauna(h, a, FaunaMorph.BLUE_WHALE, Vec3.atBottomCenterOf(a.pos));
    h.assertTrue(
        !EcosystemWater.water(h.getLevel(), e.position().add(0, -(1. / 9 + 1. / 16), 0)),
        "Below feet is rock, not water");
    h.assertTrue(
        EcosystemWater.water(h.getLevel(), e.position().add(0, .05, 0)), "Lower body is in water");
    h.assertTrue(
        (boolean) invoke(e, "aquaticContact", new Class[] {}),
        "Submerged whale retains aquatic contact at the floor");
    h.assertTrue(
        h.getLevel().noCollision(e, e.getBoundingBox()),
        "Original native body fits above the floor");
    Movement019GameTests.done(h, a);
  }
}

