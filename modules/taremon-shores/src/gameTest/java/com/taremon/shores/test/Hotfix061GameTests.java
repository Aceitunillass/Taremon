package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.network.InspectorNetwork;
import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.overlay.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_hotfix061_qa")
@PrefixGameTestTemplate(false)
public final class Hotfix061GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_hotfix061_qa", timeoutTicks = 40)
  public static void narrowShallowWaterProvidesRealShortRoutesWithoutChangingTheRayBody(
      GameTestHelper h) throws Exception {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        for (int y = 0; y < 3; y++)
          l.setBlock(
              a.pos.offset(x, y, z),
              (Math.abs(x) <= 1 && Math.abs(z) <= 1 && y == 0 ? Blocks.WATER : Blocks.STONE)
                  .defaultBlockState(),
              2);
    var ray =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.STINGRAY, Vec3.atBottomCenterOf(a.pos).add(0, .1, 0));
    var before = ray.getBoundingBox();
    var m =
        MetabolicBody.class.getDeclaredMethod(
            "waterRoutes", ServerLevel.class, EcosystemData.Anchor.class);
    m.setAccessible(true);
    var points = (List<Vec3>) m.invoke(ray, l, a);
    h.assertTrue(
        !points.isEmpty() && points.stream().anyMatch(p -> p.distanceTo(ray.position()) < .6),
        "Available nearby water is not rejected because all probes start 1.5 blocks away");
    h.assertTrue(ray.getBoundingBox().equals(before), "Native hitbox retained");
    for (var p : points)
      h.assertTrue(
          l.noCollision(ray, before.move(p.subtract(ray.position()))),
          "No route crosses the chamber wall");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix061_qa", timeoutTicks = 40)
  public static void virtualWaveWaterIsNotAcceptedAsADryGullPerch(GameTestHelper h)
      throws Exception {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    TerrainFixture.ready(l, a);
    TerrainFixture.moon(l, a);
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(l);
    var profile = data.forAnchor(l, a);
    data.orbital(profile.sunPosition()).basinOrigin = 1;
    a.clock.restore(2, 8000);
    a.debugEnvironment.tide =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.TideOverride.HIGH;
    a.debugEnvironment.waves =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.WaveOverride.CALM;
    var source = a.pos.offset(0, 3, 0);
    var env = a.environment(l);
    env.debugBudget();
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        var q = source.offset(x, 0, z);
        long key =
            a.grid(l.dimension().location().toString())
                .cellAt(q.getX() + .5, q.getY() + .5, q.getZ() + .5);
        a.spatial(l).request(key);
        env.cell(key);
      }
    var surface = EcosystemWater.surface(l, a, source);
    h.assertTrue(
        surface != null && surface.top() > source.getY() + 1.1,
        "Authored high tide rises into air blocks");
    var at = new Vec3(source.getX() + .5, source.getY() + 1.01, source.getZ() + .5);
    var gull = ShoreContent.GULL.get().create(l);
    gull.ecosystemId = a.id;
    gull.setPos(at);
    h.assertTrue(
        l.getFluidState(BlockPos.containing(at)).isEmpty()
            && EcosystemWater.water(l, a, at.add(0, .05, 0)),
        "This is virtual tide water, not a vanilla water block");
    var dry = FlightBody.class.getDeclaredMethod("dryBox", Vec3.class);
    dry.setAccessible(true);
    h.assertTrue(
        !(boolean) dry.invoke(gull, at),
        "Water below the rendered crest is not a dry perch or escape destination");
    h.assertTrue(
        (boolean) dry.invoke(gull, at.add(0, 4, 0)), "Loaded air above the tide is still allowed");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix061_qa", timeoutTicks = 30)
  public static void creatureSheetKeepsTheSameAnchorOverlaySubscription(GameTestHelper h)
      throws Exception {
    var p = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
    var type = Class.forName("com.taremon.shores.network.InspectorNetwork$Subscription");
    var ctor =
        type.getDeclaredConstructor(UUID.class, net.minecraft.server.level.ServerPlayer.class);
    ctor.setAccessible(true);
    var viewers = InspectorNetwork.class.getDeclaredField("viewers");
    viewers.setAccessible(true);
    var map = (Map<UUID, Object>) viewers.get(null);
    var spatial = type.getDeclaredField("spatial");
    spatial.setAccessible(true);
    var id = new UUID(61, 1);
    var original = ctor.newInstance(id, p);
    map.put(p.getUUID(), original);
    var subscription = (OverlaySubscription<?>) spatial.get(original);
    subscription.select(new OverlaySelection(ShoreOverlays.REGISTRY.id(), "temperature", ""));
    var sheet = ctor.newInstance(id, p);
    h.assertTrue(
        spatial.get(sheet) == subscription && subscription.selection().active(),
        "An animal sheet does not replace the active scalar subscription");
    var other = ctor.newInstance(new UUID(61, 2), p);
    h.assertTrue(
        spatial.get(other) != subscription,
        "A different Anchor never inherits this Anchor's overlay");
    InspectorNetwork.logout(p.getUUID());
    h.succeed();
  }
}
