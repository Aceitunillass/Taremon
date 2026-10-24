package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.audio.whale.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.environment.AnchorGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** Uses actual entities, section queries, propagation, planner and receipt memories. */
@GameTestHolder("taremon_perception_qa")
@PrefixGameTestTemplate(false)
public final class PerceptionOptimizationGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(h.getLevel()).add(p, AnchorGeometry.CUBE_93);
    h.assertTrue(a != null, "Anchor created");
    a.simulationRate(0);
    for (int x = -9; x <= 9; x++)
      for (int y = 0; y <= 5; y++)
        for (int z = -9; z <= 9; z++)
          h.getLevel().setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    return a;
  }

  private static ForagingBody whale(GameTestHelper h, EcosystemData.Anchor a, int x, int z) {
    var e = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.BLUE_WHALE).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + x + .5, a.pos.getY() + 1, a.pos.getZ() + z + .5);
    e.setNoGravity(true);
    e.setInvulnerable(true);
    e.setNoAi(true);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  @SuppressWarnings("unchecked")
  private static Object prepare(GameTestHelper h, EcosystemData.Anchor a, List<ForagingBody> whales)
      throws Exception {
    a.clock.rate(2);
    var m =
        WhaleCoordinator.class.getDeclaredMethod(
            "state", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
    m.setAccessible(true);
    var state = m.invoke(null, h.getLevel(), a);
    var clock = state.getClass().getDeclaredField("clock");
    clock.setAccessible(true);
    clock.setLong(state, 1000);
    var cooldown = state.getClass().getDeclaredField("socialAfter");
    cooldown.setAccessible(true);
    var map = (Map<UUID, Long>) cooldown.get(state);
    for (var w : whales) map.put(w.getUUID(), Long.MAX_VALUE);
    return state;
  }

  @SuppressWarnings("unchecked")
  private static void call(GameTestHelper h, Object state, ForagingBody caller) throws Exception {
    var f = state.getClass().getDeclaredField("socialAfter");
    f.setAccessible(true);
    var map = (Map<UUID, Long>) f.get(state);
    map.put(caller.getUUID(), 0L);
    h.assertTrue(WhaleCoordinator.request(caller), "Actual call scheduled");
    map.put(caller.getUUID(), Long.MAX_VALUE);
  }

  private static void finish(GameTestHelper h, EcosystemData.Anchor a, List<ForagingBody> whales) {
    whales.forEach(ForagingBody::discard);
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    WhaleCoordinator.tick(h.getLevel());
    h.succeed();
  }

  private static void scenario(
      GameTestHelper h, boolean silent, boolean blocked, boolean far, boolean alone) {
    var a = arena(h);
    var first = whale(h, a, -3, 0);
    var all = new ArrayList<ForagingBody>();
    all.add(first);
    var second = alone ? null : whale(h, a, 3, 0);
    if (second != null) {
      second.setSilent(silent);
      all.add(second);
    }
    if (far) {
      first.setPos(a.pos.getX() - 40, a.pos.getY() + 1, a.pos.getZ() - 40);
      second.setPos(a.pos.getX() + 40, a.pos.getY() + 1, a.pos.getZ() + 40);
      for (var w : all)
        for (int x = -2; x <= 2; x++)
          for (int y = -1; y <= 3; y++)
            for (int z = -2; z <= 2; z++)
              h.getLevel()
                  .setBlock(w.blockPosition().offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    }
    if (blocked)
      for (int y = 0; y <= 5; y++)
        for (int z = -9; z <= 9; z++)
          h.getLevel().setBlock(a.pos.offset(0, y, z), Blocks.STONE.defaultBlockState(), 2);
    var positions = all.stream().map(ForagingBody::position).toList();
    h.onEachTick(
        () -> {
          for (int i = 0; i < all.size(); i++) {
            all.get(i).setPos(positions.get(i));
            all.get(i).setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
          }
        });
    h.runAfterDelay(
        4,
        () -> {
          try {
            var state = prepare(h, a, all);
            call(h, state, first);
          } catch (Exception e) {
            throw new RuntimeException(e);
          }
        });
    h.runAfterDelay(
        550,
        () -> {
          var d = WhaleCoordinator.hearingDiagnostics(h.getLevel(), a.id);
          if (alone || blocked || far) {
            h.assertTrue(
                d.receivedSignals() == 0 && d.replies() == 0,
                "No received signal or invented reply");
          } else {
            h.assertTrue(
                WhaleCoordinator.lastHeard(h.getLevel(), a.id, second.getUUID(), first.getUUID())
                    .isPresent(),
                "Actual receiver heard caller");
            if (silent) {
              h.assertTrue(d.replies() == 0, "Silent listener receives and chooses not to reply");
              h.assertTrue(
                  WhaleCoordinator.lastHeard(h.getLevel(), a.id, first.getUUID(), second.getUUID())
                      .isEmpty(),
                  "Caller never learns unreturned voice");
            } else
              h.assertTrue(
                  d.replies() > 0
                      && WhaleCoordinator.lastHeard(
                              h.getLevel(), a.id, first.getUUID(), second.getUUID())
                          .isPresent(),
                  "Response is a real received signal");
          }
          finish(h, a, all);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 580)
  public static void aloneProducesNoInventedAnswer(GameTestHelper h) {
    scenario(h, false, false, false, true);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 580)
  public static void pairReceivesRealResponse(GameTestHelper h) {
    scenario(h, false, false, false, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 580)
  public static void listenerCanHearAndRemainSilent(GameTestHelper h) {
    scenario(h, true, false, false, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 580)
  public static void dryBarrierBlocksDirectWaterPath(GameTestHelper h) {
    scenario(h, false, true, false, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 580)
  public static void outOfRangeDoesNotRevealExistence(GameTestHelper h) {
    scenario(h, false, false, true, false);
  }
}
