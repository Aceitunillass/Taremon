package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.guide.*;
import com.taremon.shores.inspection.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_guide070_qa")
@PrefixGameTestTemplate(false)
public final class Guide070GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void passiveContactNeverInjectsVelocityAcrossBodyFamilies(GameTestHelper h) {
    var level = h.getLevel();
    var entities = new ArrayList<Entity>();
    for (var type : ShoreContent.CREATURES.values()) entities.add(type.get().create(level));
    for (var type : ShoreContent.FAUNA.values()) entities.add(type.get().create(level));
    entities.add(ShoreContent.GULL.get().create(level));
    entities.add(ShoreContent.CNIDARIAN.get().create(level));
    entities.add(ShoreContent.BORING_SPONGE.get().create(level));
    entities.add(ShoreContent.CARCASS.get().create(level));
    var player = FakePlayerFactory.getMinecraft(level);
    var origin = h.absolutePos(new BlockPos(2, 4, 2));
    player.setPos(origin.getX(), origin.getY(), origin.getZ());
    for (var entity : entities) {
      entity.setPos(player.getX() + .1, player.getY(), player.getZ() + .1);
      entity.setDeltaMovement(Vec3.ZERO);
      player.setDeltaMovement(Vec3.ZERO);
      entity.push(player);
      if (entity.isPushable()) player.push(entity);
      h.assertTrue(
          entity.getDeltaMovement().lengthSqr() == 0 && player.getDeltaMovement().lengthSqr() == 0,
          "No passive impulse: " + entity.getType());
      h.assertTrue(!entity.isPushable(), "Passive push disabled consistently");
      entity.push(.1, .2, .3);
      h.assertTrue(
          entity.getDeltaMovement().distanceToSqr(new Vec3(.1, .2, .3)) < 1e-12,
          "Explicit forces preserved: " + entity.getType());
      entity.discard();
    }
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void habitatReadDoesNotMaterializeUnknownCells(GameTestHelper h) {
    var level = h.getLevel();
    var at = h.absolutePos(new BlockPos(32, 20, 32));
    var a =
        EcosystemData.get(level).add(at, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    var p = FakePlayerFactory.getMinecraft(level);
    p.setPos(at.getX(), at.getY() + 2, at.getZ());
    int before = a.biology.cells().size();
    var q = new com.google.gson.JsonObject();
    q.addProperty("x", at.getX() + 1);
    q.addProperty("y", at.getY() + 2);
    q.addProperty("z", at.getZ());
    var result = GuideHabitat.sample(p, q);
    h.assertTrue(result.getAsJsonArray("matches").isEmpty(), "Unknown cell cannot invent fitness");
    h.assertTrue(a.biology.cells().size() == before, "Guide must not allocate biology");
    EcosystemData.get(level).remove(level, a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void biologyCardsExposeSameGuideIdentityForEveryMorph(GameTestHelper h) {
    for (var entry : ShoreContent.CREATURES.entrySet()) {
      var e = entry.getValue().get().create(h.getLevel());
      var key = GuideCatalog.key(e);
      h.assertTrue(GuideCatalog.entry(key) != null, "Registered guide entry");
      var document = ShoreWorkspace.overview(h.getLevel(), null, e.getUUID());
      e.discard();
    }
    for (var entry : ShoreContent.FAUNA.entrySet()) {
      var e = entry.getValue().get().create(h.getLevel());
      h.assertTrue(
          GuideCatalog.key(e).startsWith(entry.getKey().key()), "Common architecture identity");
      e.discard();
    }
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void distantOrHiddenBodiesDoNotDiscoverPhenotypes(GameTestHelper h) {
    var p = FakePlayerFactory.getMinecraft(h.getLevel());
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.setPos(p.getX() + 40, p.getY(), p.getZ());
    h.assertTrue(!GuideNetwork.visible(p, e), "Far is not observed");
    e.setPos(p.position());
    e.setInvisible(true);
    h.assertTrue(!GuideNetwork.visible(p, e), "Invisible is not observed");
    e.discard();
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void rayGlidesAcrossFloorWithoutTreatingFlexibleWingAsSolidBlock(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var level = h.getLevel();
    var origin = Vec3.atBottomCenterOf(a.pos);
    var ray =
        Movement019GameTests.fauna(h, a, com.taremon.shores.fauna.FaunaMorph.STINGRAY, origin);
    level.setBlock(
        a.pos.offset(2, 0, 1), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        com.taremon.shores.biology.OrganismObstacles.clear(ray, new Vec3(0, 0, 2)),
        "Flexible wing contact is outside the native solid body");
    Reef327GameTests.field(ray, "action", "EXPLORE");
    Reef327GameTests.field(ray, "destination", origin.add(0, 0, 4));
    for (int i = 0; i < 75; i++) Reef327GameTests.call(ray, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        ray.position().distanceTo(origin) > 2.5,
        "Continuous floor-level swimming at the calibrated rate");
    h.assertTrue(
        Math.abs(ray.getY() - origin.y) < .001,
        "No ground clipping or forced lift on an unobstructed floor");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_guide070_qa", timeoutTicks = 40)
  public static void swimmingLedgeRouteRisesBeforeCrossingAndRetainsBodyClearance(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var level = h.getLevel();
    var origin = Vec3.atBottomCenterOf(a.pos);
    var ray =
        Movement019GameTests.fauna(h, a, com.taremon.shores.fauna.FaunaMorph.STINGRAY, origin);
    level.setBlock(
        a.pos.offset(0, 0, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
    var plan =
        com.taremon.shores.biology.AquaticObstacleRoute.lift(
            ray,
            origin.add(0, 0, 4),
            v ->
                a.contains(v.x, v.y, v.z)
                    && level
                        .getFluidState(BlockPos.containing(v))
                        .is(net.minecraft.tags.FluidTags.WATER));
    h.assertTrue(plan != null, "A loaded underwater ledge has a bounded two-leg route");
    h.assertTrue(
        plan.ascent().y >= origin.y + 1 && plan.ascent().z == origin.z,
        "Rise before crossing the block face");
    h.assertTrue(plan.exit().z > origin.z + 2.5, "Crest waypoint clears the complete solid body");
    Reef327GameTests.field(ray, "action", "HABITAT");
    Reef327GameTests.field(ray, "destination", origin.add(0, 0, 4));
    for (int i = 0; i < 180; i++) {
      Reef327GameTests.call(ray, "steer", new Class[] {double.class}, 1);
      h.assertTrue(
          level.noCollision(ray, ray.getBoundingBox().deflate(1e-6)),
          "Every intermediate body pose remains outside blocks");
    }
    h.assertTrue(
        ray.getZ() > origin.z + 2.5,
        "Swimmer passes the ledge rather than staying stuck on the floor");
    Movement019GameTests.done(h, a);
  }
}
