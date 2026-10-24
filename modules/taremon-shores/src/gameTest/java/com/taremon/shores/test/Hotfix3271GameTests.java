package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_hotfix3271_qa")
@PrefixGameTestTemplate(false)
public final class Hotfix3271GameTests {
  static Object call(Object e, String n, Class<?>[] t, Object... v) {
    return Reef327GameTests.call(e, n, t, v);
  }

  static void field(Object e, String n, Object v) {
    Reef327GameTests.field(e, n, v);
  }

  static ForagingBody animal(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m) {
    var e = (ForagingBody) ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    field(e, "cell", Reef327GameTests.cell(h, a, e));
    field(e, "moisture", 1.);
    field(e, "energy", 1.);
    return e;
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix3271_qa", timeoutTicks = 30)
  public static void nativeBlowholeAirContactAndSustainedSurfaceAscent(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    e.setYRot(0);
    field(e, "air", .1);
    var start = e.position();
    var target = (Vec3) call(e, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(target != null, "Loaded reachable water surface");
    field(e, "surface", target);
    field(e, "action", "SURFACE");
    for (int n = 0; n < 180; n++) {
      if (n % 20 == 0) {
        var refreshed = (Vec3) call(e, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
        h.assertTrue(
            refreshed != null,
            "Sensing retains water below a blowhole already in the tidal air block");
        field(e, "surface", refreshed);
      }
      call(e, "steer", new Class[] {double.class}, 1);
    }
    h.assertTrue(e.getY() > start.y + 1, "Motor actually ascends rather than just animating");
    h.assertTrue(
        (boolean) call(e, "breathesAir", new Class[] {}),
        "Native atlas blowhole reaches real air, including arrival precision");
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.inspectFields().get("Atmospheric air").getAsDouble() > .1,
        "Actual atmospheric reserve replenished");
    var hole = (Vec3) call(e, "blowhole", new Class[] {});
    h.assertTrue(
        Math.abs(hole.y - e.getY() - 32.02 / 16) < 1e-10,
        "Physical point matches the actual native black skin pixel");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix3271_qa", timeoutTicks = 30)
  public static void tideWaterIsNavigableButNeverPassesThroughSolidBlocks(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    var source = a.pos.offset(0, 3, 0);
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(h.getLevel());
    var profile = data.forAnchor(h.getLevel(), a);
    data.orbital(profile.sunPosition()).basinOrigin = 1;
    a.clock.restore(2, 8000);
    a.debugEnvironment.tide =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.TideOverride.HIGH;
    a.debugEnvironment.waves =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.WaveOverride.CALM;
    var env = a.environment(h.getLevel());
    env.debugBudget();
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        var q = source.offset(x, 0, z);
        long key =
            a.grid(h.getLevel().dimension().location().toString())
                .cellAt(q.getX() + .5, q.getY() + .5, q.getZ() + .5);
        a.spatial(h.getLevel()).request(key);
        env.cell(key);
      }
    var water = EcosystemWater.surface(h.getLevel(), a, source);
    h.assertTrue(
        water != null && water.top() > water.base(),
        "Actual Moon surface adds physical tidal water");
    field(e, "action", "SURFACE");
    for (int n = 0; n < 220; n++) {
      if (n % 20 == 0) {
        var goal = (Vec3) call(e, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
        h.assertTrue(
            goal != null, "Repeated sensing continues the ascent through elevated tidal water");
        field(e, "surface", goal);
      }
      call(e, "steer", new Class[] {double.class}, 1);
    }
    h.assertTrue(
        (boolean) call(e, "breathesAir", new Class[] {}),
        "Actual whale motor surfaces through high tide rather than stopping at vanilla height");
    var p = new Vec3(source.getX() + .5, (water.base() + water.top()) / 2, source.getZ() + .5);
    h.assertTrue(
        EcosystemWater.water(h.getLevel(), a, p), "Visible elevated water counts as water");
    e.setPos(p.add(0, -.05, 0));
    h.assertTrue(e.isInWater(), "Common biological Entity water contact mixin is active");
    var hole = (Vec3) call(e, "blowhole", new Class[] {});
    e.setPos(e.position().add(p.x - hole.x, water.top() - hole.y - .03, p.z - hole.z));
    h.assertTrue(
        !(boolean) call(e, "breathesAir", new Class[] {}),
        "Submerged blowhole cannot breathe through rendered high tide");
    e.setPos(e.position().add(0, .1, 0));
    h.assertTrue(
        (boolean) call(e, "breathesAir", new Class[] {}),
        "Exposed native blowhole breathes above actual tide");
    for (var morph : ShoreMorph.values()) {
      var legacy = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
      legacy.ecosystemId = a.id;
      legacy.setPos(p.add(0, -.05, 0));
      h.assertTrue(legacy.isInWater(), "Existing fauna shares tidal water contact: " + morph);
    }
    a.simulationRate(0);
    var at = BlockPos.containing(p);
    h.getLevel().setBlock(at, Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        !EcosystemWater.water(h.getLevel(), a, p),
        "Water cannot cross an actual terrain obstruction at "
            + p
            + " block="
            + h.getLevel().getBlockState(at)
            + " shape="
            + h.getLevel().getBlockState(at).getCollisionShape(h.getLevel(), at)
            + " within="
            + h.getLevel().getBlockState(at).getCollisionShape(h.getLevel(), at).toAabbs().stream()
                .anyMatch(b -> b.move(at).contains(p)));
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix3271_qa", timeoutTicks = 30)
  public static void hagfishSwimsVerticallyAndBurrowsItsWholeBody(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = animal(h, a, FaunaMorph.HAGFISH);
    var at = e.position();
    field(e, "action", "EXPLORE");
    field(e, "destination", at.add(0, 1, 0));
    for (int n = 0; n < 15; n++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(e.getY() > at.y + .05, "Hagfish motor can use a true 3D water route");
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        for (int y = -2; y < 0; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.SAND.defaultBlockState(), 2);
    e.setPos(at.x, a.pos.getY(), at.z);
    field(e, "action", "BURROW_ENTER");
    h.assertTrue(
        (boolean)
            call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.),
        "Whole-body granular entry accepted");
    e.tick();
    for (int n = 0; n < 50; n++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(e.fullyBuried(), "Committed entry completes in granular sediment");
    var underground = e.position();
    field(e, "action", "BURIED_TRAVEL");
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    for (int n = 0; n < 45; n++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        e.position().distanceToSqr(underground) > .01, "Actually translates below substrate");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_hotfix3271_qa", timeoutTicks = 30)
  public static void whaleFleeUsesFasterRealPropulsion(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    var p = e.position();
    field(e, "action", "EXPLORE");
    field(e, "destination", p.add(0, 0, 3));
    call(e, "steer", new Class[] {double.class}, 1);
    double normal = e.position().distanceTo(p);
    e.setPos(p);
    field(e, "action", "FLEE");
    field(e, "destination", p.add(0, 0, 3));
    call(e, "steer", new Class[] {double.class}, 1);
    double flee = e.position().distanceTo(p);
    h.assertTrue(
        flee > normal * 3.9,
        "Flee translates four times faster, not merely faster flapping: " + normal + " -> " + flee);
    Reef327GameTests.done(h, a);
  }
}
