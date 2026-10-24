package com.taremon.shores.test;

import com.taremon.anchorlib.ai.*;
import com.taremon.shores.ecology.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_mobility_recovery_qa")
@PrefixGameTestTemplate(false)
public final class MobilityRecoveryGameTests {
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void completedGoalCannotFreezeAnEmergenceTransition(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    a.clock.restore(2, 100);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    for (var morph :
        java.util.List.of(
            ShoreMorph.CHONKY_SHRIMP,
            ShoreMorph.MANTIS_SHRIMP,
            ShoreMorph.PRAWN,
            ShoreMorph.CRAYFISH,
            ShoreMorph.MUREX,
            ShoreMorph.TURBAN_SNAIL)) {
      var c = Coordinated019GameTests.creature(h, a, morph, Coordinated019GameTests.center(a));
      c.setState("EMERGING", "emerge", "Regression: previous goal already finished");
      Reef327GameTests.field(c, "stateStart", -1000L);
      Reef327GameTests.field(c, "nextDecision", Long.MAX_VALUE);
      var s = c.decisionState();
      s.commitment = new UtilityEngine.Commitment("REST", new TargetKey.NoTarget(), 0, 17);
      s.completedCommitId = 17;
      c.tick();
      h.assertTrue(
          !c.state().equals("EMERGING"),
          "Physical emergence advances after prior goal completion: " + morph);
      h.assertTrue(
          s.completedCommitId == 17,
          "Finishing a transition must not rerun/reward a completed goal");
      c.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void intrusionUsesTheClaimedResourceCentre(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c =
        Coordinated019GameTests.creature(
            h, a, ShoreMorph.CHONKY_SHRIMP, Coordinated019GameTests.center(a));
    var rival =
        Coordinated019GameTests.creature(h, a, ShoreMorph.CHONKY_SHRIMP, c.position().add(0, 0, 2));
    c.setYRot(0);
    c.home = a.pos.offset(-12, 0, 0);
    c.resourceCenter = a.pos;
    Reef327GameTests.field(c, "localEntities", java.util.List.of(rival));
    h.assertTrue(
        (Boolean) Reef327GameTests.call(c, "territorialIntrusion", new Class[] {}),
        "Intruder at the defended resource cannot be ignored because an old home is elsewhere");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void territorialSurrenderDoesNotExcludeTheWholeEcosystem(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var winner =
        Coordinated019GameTests.creature(
            h, a, ShoreMorph.CHONKY_SHRIMP, Coordinated019GameTests.center(a));
    var loser =
        Coordinated019GameTests.creature(
            h, a, ShoreMorph.CHONKY_SHRIMP, winner.position().add(0, 0, 1));
    Reef327GameTests.call(
        winner,
        "expelChonky",
        new Class[] {
          EcosystemData.Anchor.class,
          com.taremon.shores.entity.ArticulatedBody.class,
          com.taremon.shores.entity.ArticulatedBody.class,
          long.class
        },
        a,
        loser,
        winner,
        0L);
    h.assertTrue(
        !loser.excludedFrom(a.id, 0),
        "Defeat loses a local claim, not eligibility for the whole Anchor");
    h.assertTrue(a.id.equals(loser.ecosystemId), "Retreat retains ecosystem membership");
    h.assertTrue(loser.threatLevel() > 0, "Retreat is driven by remembered actual opponent");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void territorialDisplayActuallyProgressesToAContest(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var c =
        Coordinated019GameTests.creature(
            h, a, ShoreMorph.CHONKY_SHRIMP, Coordinated019GameTests.center(a));
    var rival =
        Coordinated019GameTests.creature(h, a, ShoreMorph.CHONKY_SHRIMP, c.position().add(0, 0, 1));
    c.setYRot(0);
    c.home = a.pos;
    c.hunger = 0;
    c.energy = 1000;
    c.happiness = 1000;
    c.setState("TERRITORIAL_DISPLAY", "territorial_display", "Display complete");
    Reef327GameTests.field(c, "stateStart", -1000L);
    Reef327GameTests.field(c, "territorialDrive", 1.);
    Reef327GameTests.field(c, "localEntities", java.util.List.of(rival));
    c.runSharedDecision(a, 1000);
    h.assertTrue(
        c.state().equals("TERRITORIAL_FIGHT"),
        "A finished display progresses instead of repeatedly displaying: "
            + c.state()
            + " "
            + c.biologicalDecision().debug());
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void shrimpBesideAWallDoesNotSuffocateOutsideItsPhysicalBody(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var wall = a.pos.offset(1, 0, 0);
    for (var morph :
        java.util.List.of(
            ShoreMorph.PRAWN,
            ShoreMorph.MANTIS_SHRIMP,
            ShoreMorph.CHONKY_SHRIMP,
            ShoreMorph.CRAYFISH)) {
      var c = Coordinated019GameTests.creature(h, a, morph, Coordinated019GameTests.center(a));
      c.setYRot(0);
      double half = c.getBoundingBox().maxX - c.getX();
      c.setPos(wall.getX() - half - .01, a.pos.getY() + .1, a.pos.getZ() + .5);
      h.getLevel()
          .setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
      h.assertTrue(
          h.getLevel().noCollision(c, c.getBoundingBox()),
          "Physical shrimp body clears wall: " + morph);
      h.assertTrue(!c.isInWall(), "Adjacent wall must not cause false suffocation: " + morph);
      var inside = c.blockPosition();
      h.getLevel()
          .setBlock(inside, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
      h.assertTrue(c.isInWall(), "Real solid-body obstruction still suffocates: " + morph);
      h.getLevel()
          .setBlock(inside, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
      h.getLevel()
          .setBlock(wall, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
      c.discard();
    }
    Reef327GameTests.done(h, a);
  }
  @GameTest(template="empty",timeoutTicks=30)
  public static void oldAnchorExclusionIsRetiredWhenLoadingExistingAnimals(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.CHONKY_SHRIMP,Coordinated019GameTests.center(a));
    var saved=c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    saved.putUUID("ExcludedAnchor",a.id);saved.putLong("ExpelledUntil",Long.MAX_VALUE);
    saved.putString("State","EXPELLED");
    var copy=com.taremon.shores.ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
    copy.load(saved);
    h.assertTrue(!copy.excludedFrom(a.id,0),"Old saves cannot retain ecosystem-wide territorial exclusion");
    h.assertTrue(a.id.equals(copy.ecosystemId),"Existing ecosystem membership retained");
    h.assertTrue(copy.hunger==c.hunger && copy.energy==c.energy && copy.genetics.genome().equals(c.genetics.genome()),
        "Migration preserves needs and genome");
    h.assertTrue(copy.state().equals("IDLE"),"Old forced-expulsion pose is released");
    Reef327GameTests.done(h,a);
  }

  @GameTest(template="empty",timeoutTicks=30)
  public static void acuteHungerAndThreatSuppressTerritorialChallenges(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);
    var c=Coordinated019GameTests.creature(h,a,ShoreMorph.CHONKY_SHRIMP,Coordinated019GameTests.center(a));
    var rival=Coordinated019GameTests.creature(h,a,ShoreMorph.CHONKY_SHRIMP,c.position().add(0,0,1));
    c.setYRot(0);c.home=a.pos;c.energy=1000;c.hunger=1000;
    Reef327GameTests.field(c,"territorialDrive",1.);
    Reef327GameTests.field(c,"localEntities",java.util.List.of(rival));
    c.runSharedDecision(a,1000);
    h.assertTrue(!c.biologicalAction().equals("TERRITORY"),"Acute hunger cannot select territorial display");
    c.hunger=0;
    Reef327GameTests.call(c,"rememberThreat",new Class[]{net.minecraft.world.entity.LivingEntity.class,double.class},rival,1.);
    c.runSharedDecision(a,1040);
    h.assertTrue(!c.biologicalAction().equals("TERRITORY"),"Actual remembered danger suppresses a new territorial contest");
    Reef327GameTests.done(h,a);
  }

}
