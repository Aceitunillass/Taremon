package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.reef.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_visual078_qa")
@PrefixGameTestTemplate(false)
public final class VisualMotion078GameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var l=h.getLevel();
    var p=h.absolutePos(new net.minecraft.core.BlockPos(0,20,0));
    var a=EcosystemData.get(l).add(p,new com.taremon.anchorlib.environment.AnchorGeometry(
        com.taremon.anchorlib.environment.AnchorShape.CUBE,3,3));
    h.assertTrue(a!=null,"Independent loaded fixture");a.simulationRate(0);
    for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++) {
      l.setBlock(p.offset(x,-1,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
      for(int y=0;y<3;y++)l.setBlock(p.offset(x,y,z),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),2);
    }
    return a;
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void retractedShellFallsPastSoftAnemoneTentacleVolume(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var at = Vec3.atBottomCenterOf(a.pos);
    var polyp = ShoreContent.CNIDARIAN.get().create(l);
    polyp.setPos(at);
    polyp.initialize(a, CnidarianMorph.ANEMONE, true);
    polyp.attachment().substrate(a.pos.below().asLong());
    l.addFreshEntity(polyp);
    var clam = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
    clam.ecosystemId = a.id;
    clam.setPos(at.add(0, .872, 0));
    l.addFreshEntity(clam);
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("clam_shell");
    shell.step(shell.total());
    l.addFreshEntity(shell);
    shell.attach(clam);
    h.runAfterDelay(20, () -> {
    a.clock.rate(2);
    a.clock.advance(l.getGameTime() + 1, true);
    clam.tick();
    clam.setState("RETRACTED", "retract", "Saved Kariba hovering state above soft tentacles");
    h.assertTrue(l.getEntities(clam,polyp.getBoundingBox().inflate(.01)).contains(polyp),
        "Fixture must expose its actual entity collision before testing contact");
    double y = clam.getY();
    for (int i = 0; i < 25; i++) clam.travel(Vec3.ZERO);
    h.assertTrue(
        clam.getY() < y - .1,
        "Soft tentacle sweep cannot act as an invisible shelf: " + clam.position());
    h.assertTrue(
        clam.getY() >= polyp.getBoundingBox().maxY - .001,
        "Rigid polyp core remains a physical obstacle clam="+clam.getY()+" polyp="+polyp.getBoundingBox()+" collidable="+clam.canCollideWith(polyp));
    h.assertTrue(
        clam.shellId.equals(shell.getUUID()), "Gravity retains the actual shell association");
    System.out.println("HOTFIX078 shell_soft_tentacle_support=passed rigid_core=retained");
    shell.discard();
    clam.discard();
    polyp.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);
    h.succeed();
    });
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void shellFallsThroughGapsButRestsOnRealReefBranches(GameTestHelper h)
      throws Exception {
    var a = arena(h);
    var reef = Reef327GameTests.reef(h, a);
    var field = ReefEchinodermEntity.class.getDeclaredField("growth");
    field.setAccessible(true);
    var growth = (com.taremon.shores.reef.ReefGrowth) field.get(reef);
    growth.units.clear();
    growth.units.add(new com.taremon.shores.biology.CoralShape.Unit(-3, 0, 0));
    growth.units.add(new com.taremon.shores.biology.CoralShape.Unit(3, 0, 0));
    Reef327GameTests.call(reef, "syncReef", new Class[] {});
    var clam = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    clam.ecosystemId = a.id;
    clam.setPos(reef.position().add(0, 1.2, 0));
    h.getLevel().addFreshEntity(clam);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    shell.kind("clam_shell");
    shell.step(shell.total());
    h.getLevel().addFreshEntity(shell);
    shell.attach(clam);
    h.runAfterDelay(20, () -> {
    a.clock.rate(2);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    clam.tick();
    clam.setState("RETRACTED", "retract", "Physical gap regression");
    for (int i = 0; i < 45; i++) clam.travel(Vec3.ZERO);
    h.assertTrue(
        clam.getY() < reef.getY() + .05,
        "No invisible shelf spanning disconnected reef branches: " + clam.position());
    var branch = reef.rigidCollisionBoxes().get(0);
    h.assertTrue(h.getLevel().getEntities(clam,reef.getBoundingBox().inflate(.01)).contains(reef),
        "Fixture must expose its actual reef collision before testing support");
    clam.setPos(branch.getCenter().x, reef.getY() + 1.2, branch.getCenter().z);
    clam.setDeltaMovement(Vec3.ZERO);
    for (int i = 0; i < 45; i++) clam.travel(Vec3.ZERO);
    h.assertTrue(
        Math.abs(clam.getY() - branch.maxY) < .002,
        "Real reef core still supports physical contact y="+clam.getY()+" branch="+branch+" settled="+reef.settled()+" collidable="+clam.canCollideWith(reef)+" query="+h.getLevel().getEntityCollisions(clam,clam.getBoundingBox().inflate(.1)));
    System.out.println("HOTFIX078 compound_reef_gap=passed real_branch_support=passed");
    shell.discard();
    clam.discard();
    reef.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);
    h.succeed();
    });
  }

  private static Object destination(Object e) throws Exception {
    var f = MetabolicBody.class.getDeclaredField("destination");
    f.setAccessible(true);
    return f.get(e);
  }

  @GameTest(template = "empty", timeoutTicks = 120)
  public static void freeReefLarvaNeverSelectsSettledMaintenanceAndKeepsItsRoute(GameTestHelper h)
      throws Exception {
    var a = arena(h);
    var e =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.born(Genome17.baseline(), null, null, .3);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 1.2, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    var candidates =
        (java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>)
            Reef327GameTests.call(e, "bodyCandidates", new Class[] {EcosystemData.Anchor.class}, a);
    // Verify the actual scored availability, not a separate hand-written policy.
    for (var c : candidates)
      if (c.action().equals("REEF_MAINTAIN") || c.action().equals("REEF_RETRACT"))
        h.assertTrue(
            !c.allowed(), "Free larvae cannot execute substrate-bound colony action " + c.action());
    var goal = e.position().add(1, 0, 0);
    Reef327GameTests.field(e, "destination", goal);
    Reef327GameTests.field(e, "action", "EXPLORE");
    var executed =
        Reef327GameTests.call(
            e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
    h.assertTrue(
        Boolean.FALSE.equals(executed), "Common action remains handled by common architecture");
    h.assertTrue(
        goal.equals(destination(e)),
        "Unrelated body action must not erase a common navigation goal");
    var first = e.position();
    Reef327GameTests.call(e, "steer", new Class[] {double.class}, .5);
    var second = e.position();
    Reef327GameTests.call(e, "steer", new Class[] {double.class}, .5);
    h.assertTrue(
        first.distanceToSqr(second) > 1e-8 && second.distanceToSqr(e.position()) > 1e-8,
        "Continuous fractional movement on consecutive calls");
    e.discard();
    System.out.println(
        "HOTFIX078 reef_larva_eligibility=passed route_retention=passed fractional_motion=passed");
    EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);
    h.succeed();
  }
}
