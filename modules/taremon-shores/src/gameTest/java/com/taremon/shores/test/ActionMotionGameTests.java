package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_motion_qa")
@PrefixGameTestTemplate(false)
public final class ActionMotionGameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realMixedCrabRecipientKeepsItsChosenMate(GameTestHelper h) {
    FaunaContractGameTests.mixedCrabFemaleRetainsSelectedSuitor(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realSeahorseCourtshipStillPaysExactlyOnePaternalBrood(GameTestHelper h) {
    FaunaContractGameTests.seahorseOwnGuildCourtshipPaysOnePaternalBrood(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void sharedCourtshipRolesCannotKeepAnOldRestIntent(GameTestHelper h) {
    var a = arena(h);
    var hermit = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    hermit.ecosystemId = a.id;
    hermit.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(hermit);
    hermit.restInShelter();
    hermit.setState("RECEPTIVE", "courtship", "QA consenting recipient");
    h.assertTrue(
        hermit.biologicalIntent().equals("COURT") && hermit.state().equals("RECEPTIVE"),
        "Coastal recipient no longer claims REST during contact courtship");
    hermit.setState("IDLE", "idle", "QA end court");
    h.assertTrue(hermit.biologicalIntent().isEmpty(), "Ended court intent released");
    hermit.discard();
    for (var m : List.of(FaunaMorph.SHORE_CRAB, FaunaMorph.SEAHORSE)) {
      var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(e);
      e.reproduction.mate = UUID.randomUUID();
      e.guildCourtMove(e.position().add(1, 0, 0));
      e.guildCourtPose("COURTSHIP_APPROACH");
      h.assertTrue(
          e.biologicalAction().equals("COURT")
              && e.movementDiagnostics().get("routeActive").getAsBoolean()
              && !e.clip().equals("rest"),
          "Guild approach retains real route and court intent " + m);
      e.guildCourtMove(null);
      e.guildCourtPose("RECEPTIVE");
      h.assertTrue(
          e.biologicalAction().equals("COURT")
              && !e.movementDiagnostics().get("routeActive").getAsBoolean(),
          "Consenting recipient keeps contact pose without stale route " + m);
      e.guildCourtPose("REST");
      h.assertTrue(
          e.biologicalAction().equals("REST") && e.clip().equals("rest"),
          "Completed donor return to real rest " + m);
      e.discard();
    }
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id;
    gull.setPos(a.pos.getX() + .5, a.pos.getY() + 3, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(gull);
    gull.state("REST", "QA old rest");
    gull.state("COURT", "QA consenting recipient");
    h.assertTrue(
        gull.biologicalIntent().equals("COURT") && gull.visualAction().equals("COURT"),
        "Gull partner role and inspector agree");
    gull.state("IDLE", "QA end court");
    h.assertTrue(gull.biologicalIntent().isEmpty(), "Gull court release");
    gull.discard();
    cleanup(h, a);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -1; y < 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z), (y == -1 ? Blocks.SAND : Blocks.WATER).defaultBlockState(), 2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    a.spatial(h.getLevel()).request(0);
    return a;
  }

  private static void cleanup(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static Object call(
      Object e, Class<?> cls, String name, Class<?>[] types, Object... args) {
    try {
      var m = cls.getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static void field(Object e, Class<?> cls, String name, Object value) {
    try {
      var f = cls.getDeclaredField(name);
      f.setAccessible(true);
      f.set(e, value);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void allCoastalAdultsAndBabiesStopRoutesWhenRestingAndAfterFailure(
      GameTestHelper h) {
    var a = arena(h);
    for (var m : ShoreMorph.values())
      for (boolean baby : new boolean[] {false, true}) {
        var e = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
        e.ecosystemId = a.id;
        e.genetics.set(Genome17.baseline());
        e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
        h.getLevel().addFreshEntity(e);
        if (baby) e.born(Genome17.baseline(), null, .5);
        var point = e.position().add(.6, 0, 0);
        e.inspectionMove(point);
        h.assertTrue(
            e.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Real local route detected " + m + " baby=" + baby);
        e.setState("REST", "idle", "QA direct restful state");
        h.assertTrue(
            !e.movementDiagnostics().get("routeActive").getAsBoolean()
                && !e.getMoveControl().hasWanted(),
            "State-level stop cancels route and controller " + m + " baby=" + baby);
        e.setState(
            "EXPLORE_HABITAT",
            m.bivalve() ? "foot_walk" : m.guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk",
            "QA previous locomotion");
        e.inspectionMove(point);
        call(e, ArticulatedBody.class, "pipelineFailure", new Class[] {String.class}, "NO_ROUTE");
        h.assertTrue(
            e.state().equals("ASSESS_HABITAT")
                && e.animation().equals("sensory_orient")
                && !e.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Failure must reassess, not retain travel or sleep " + m + " baby=" + baby);
        e.discard();
      }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void allFaunaAgesRestArriveFailAndReloadWithoutStaleClips(GameTestHelper h) {
    var a = arena(h);
    for (var m : FaunaMorph.values())
      for (boolean baby : new boolean[] {false, true}) {
        var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
        e.ecosystemId = a.id;
        e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
        h.getLevel().addFreshEntity(e);
        if (baby) e.born(Genome17.baseline(), null, null, .5);
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "EXPLORE",
            "",
            "");
        field(e, MetabolicBody.class, "destination", e.position().add(1, 0, 0));
        call(
            e,
            MetabolicBody.class,
            "visual",
            new Class[] {String.class},
            m == FaunaMorph.SHORE_CRAB
                ? "sideways_walk"
                : m == FaunaMorph.SEAHORSE ? "swim" : "crawl");
        h.assertTrue(
            e.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Custom route reflected by inspector");
        Vec3 before = e.position();
        call(e, MetabolicBody.class, "steer", new Class[] {double.class}, 1);
        h.assertTrue(
            e.position().distanceToSqr(before) > 0 && !e.clip().equals("rest"),
            "Actual movement uses locomotion rather than sleep " + m + " baby=" + baby);
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "REST",
            "",
            "");
        h.assertTrue(
            e.clip().equals("rest") && !e.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Atomic rest/clip/route " + m + " baby=" + baby);
        var copy = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
        copy.load(e.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            copy.clip().equals("rest")
                && !copy.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Saved rest initializes correct clip");
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "EXPLORE",
            "",
            "");
        field(e, MetabolicBody.class, "destination", e.position());
        call(e, MetabolicBody.class, "steer", new Class[] {double.class}, 1);
        h.assertTrue(
            e.biologicalAction().equals("INSPECT")
                && e.clip().equals("idle")
                && !e.movementDiagnostics().get("routeActive").getAsBoolean(),
            "Arrival releases completed travel " + m + " baby=" + baby);
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "HUNT",
            UUID.randomUUID().toString(),
            "");
        call(
            e,
            MetabolicBody.class,
            "execute",
            new Class[] {EcosystemData.Anchor.class, double.class},
            a,
            20.);
        h.assertTrue(
            e.biologicalAction().equals("INSPECT") && e.clip().equals("idle"),
            "Lost target cannot be announced as REST or walking " + m + " baby=" + baby);
        e.discard();
      }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void paidBenthicFeedingCannotRetainSleepWhenHandlingCrossesInOneUpdate(
      GameTestHelper h) {
    var a = arena(h);
    for (var m : List.of(FaunaMorph.SEA_CUCUMBER, FaunaMorph.SHORE_CRAB))
      for (boolean baby : new boolean[] {false, true}) {
        var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
        e.ecosystemId = a.id;
        e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
        h.getLevel().addFreshEntity(e);
        if (baby) e.born(Genome17.baseline(), null, null, .5);
        var c = a.biology.cell(0);
        c.known = c.aquatic = c.oxygenKnown = true;
        c.phyto = c.zoo = c.detritus = c.abiotic = 100;
        c.oxygen = .8;
        field(e, MetabolicBody.class, "cell", c);
        field(e, MetabolicBody.class, "cellKey", 0L);
        field(e, MetabolicBody.class, "hunger", .9);
        if (m == FaunaMorph.SHORE_CRAB) {
          var algae = a.biology.spawn(0, SessileOrganism.Kind.MACROALGAE);
          algae.biomass = 8;
        }
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "REST",
            "",
            "");
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            m == FaunaMorph.SEA_CUCUMBER ? "FILTER_PLANKTON" : "GRAZE",
            "",
            "");
        double reserve = e.metabolism.reserve;
        call(
            e,
            MetabolicBody.class,
            "execute",
            new Class[] {EcosystemData.Anchor.class, double.class},
            a,
            60.);
        h.assertTrue(e.metabolism.reserve > reserve, "Paid intake on real local food " + m);
        h.assertTrue(
            e.clip().equals(m == FaunaMorph.SEA_CUCUMBER ? "forage" : "feed"),
            "Feeding clip replaces previous sleep even on large dt " + m + " baby=" + baby);
        e.discard();
      }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void cnidarianRestAndBlockedRoutesClearTargetsAndSwimmingPose(GameTestHelper h) {
    var a = arena(h);
    for (var m : CnidarianMorph.values()) {
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      e.initialize(a, m, false);
      e.genetics.set(Genome17.baseline());
      if (m == CnidarianMorph.JELLYFISH) e.cycle.mode = ModularFeeding.LifeMode.MEDUSA;
      else e.attachment().substrate(a.pos.below().asLong());
      h.getLevel().addFreshEntity(e);
      e.cycle.energy = .001;
      e.cycle.hunger = .1;
      e.cycle.metabolism.reserve = 0;
      e.cycle.movementTarget = e.position().add(2, 0, 0);
      var c = a.biology.cell(0);
      c.oxygen = .8;
      c.zoo = 0;
      e.cycle.tick(e, h.getLevel(), a, 20);
      call(e, ModularBody.class, "sync", new Class[] {});
      h.assertTrue(
          e.biologicalAction().equals("REST") && e.cycle.movementTarget == null && !e.routeActive(),
          "Quiet phase clears old cnidarian destination " + m);
      h.assertTrue(!e.animationClip().equals("swim"), "No swimming during real REST " + m);
      e.cycle.movementTarget = e.position().add(2, 0, 0);
      e.cycle.decisions.commitment =
          new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
              "HABITAT", new com.taremon.anchorlib.ai.TargetKey.NoTarget(), 0, 1);
      e.cycle.blockedRoute(e, "QA blocked water destination");
      call(e, ModularBody.class, "sync", new Class[] {});
      h.assertTrue(
          e.biologicalAction().equals("INSPECT")
              && !e.routeActive()
              && !e.animationClip().equals("swim")
              && !e.animationClip().equals("drift"),
          "Blocked route becomes real reassessment " + m);
      e.discard();
    }
    cleanup(h, a);
  }
}
