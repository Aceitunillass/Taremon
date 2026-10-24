package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_anatomy_qa")
@PrefixGameTestTemplate(false)
public final class NativeAnatomyGameTests {
  static Object get(Object e, String name) {
    for (var c = e.getClass(); c != null; c = c.getSuperclass())
      try {
        var f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(e);
      } catch (NoSuchFieldException ignored) {
      } catch (ReflectiveOperationException ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(name);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void restingSwimmersDiscardOldPropulsionButStillDriftWithoutEffort(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    TerrainFixture.ready(l, a);
    TerrainFixture.moon(l, a);
    var at = Vec3.atBottomCenterOf(a.pos).add(0, .1, 0);
    long key = a.grid(l.dimension().location().toString()).cellAt(at.x, at.y, at.z);
    var c = a.environment(l).cell(key);
    Reef327GameTests.field(c, "known", true);
    Reef327GameTests.field(c, "sourceDirty", false);
    var channels = (double[]) get(c, "values");
    channels[5] = channels[13] = .8;
    channels[6] = channels[14] = .1;
    for (var morph :
        new FaunaMorph[] {
          FaunaMorph.BLUE_WHALE,
          FaunaMorph.FORAGER_FISH,
          FaunaMorph.HAGFISH,
          FaunaMorph.DEEP_HAGFISH
        }) {
      var e = Movement019GameTests.fauna(h, a, morph, at);
      e.setNoAi(true);
      Reef327GameTests.field(e, "action", "REST");
      Reef327GameTests.field(e, "destination", at.add(0, 0, 3));
      Reef327GameTests.call(e, "steer", new Class[] {double.class}, 1);
      double expected =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
                      e, e, a.environment(l), Vec3.ZERO, 1)
                  .x
              * 8;
      double energy = e.energyScore(), hunger = e.hungerScore();
      var before = e.position();
      for (int i = 0; i < 8; i++) {
        Reef327GameTests.call(e, "steer", new Class[] {double.class}, 1);
        Reef327GameTests.call(e, "physicalSupport", new Class[] {double.class}, 1);
      }
      h.assertTrue(
          expected > 0 && Math.abs(e.getX() - before.x - expected) < 1e-6,
          "REST retains passive current displacement: " + morph + " " + e.position());
      h.assertTrue(
          e.energyScore() == energy && e.hungerScore() == hunger,
          "Drift is not paid active swimming: " + morph);
      h.assertTrue(
          e.clip().equals("rest") && get(e, "destination") == null,
          "No old locomotor target or swim clip during rest: " + morph);
      e.discard();
    }
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void manualFaunaEggsAcceptDryAirOutsideAnchorsAndRespectAllClickedFaces(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    var block = a.pos.above(9);
    l.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
    for (var morph : FaunaMorph.values()) {
      var e = ShoreContent.FAUNA.get(morph).get().create(l);
      e.setNoAi(true);
      for (var face : Direction.values()) {
        var at = ManualSpawnPlacement.onFace(e, block, face);
        e.setPos(at);
        e.refreshDimensions();
        h.assertTrue(
            ManualSpawnPlacement.clear(l, e),
            "Manual native body clears clicked solid face in air: "
                + morph
                + " "
                + face
                + " "
                + e.getBoundingBox());
      }
      e.setPos(Vec3.atBottomCenterOf(a.pos.above(12)));
      e.refreshDimensions();
      h.assertTrue(
          SafeFaunaSpawnEgg.place(l, e, e.position(), 0),
          "Manual egg accepts dry air outside any Anchor: " + morph);
      e.discard();
    }
    for (var morph : ShoreMorph.values()) {
      var e = ShoreContent.CREATURES.get(morph).get().create(l);
      e.setNoAi(true);
      var at = Vec3.atBottomCenterOf(a.pos.above(12));
      h.assertTrue(
          CoastalSpawnEgg.place(l, e, at, 0), "Coastal manual egg accepts dry air: " + morph);
      e.discard();
    }
    Movement019GameTests.done(h, a);
  }
}
