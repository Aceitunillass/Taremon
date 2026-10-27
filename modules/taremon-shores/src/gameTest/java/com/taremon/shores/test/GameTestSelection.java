package com.taremon.shores.test;

import com.taremon.shores.ecology.EcosystemData;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.*;

/** Opt-in disposable-world QA isolation. This source set never enters installable JARs. */
@EventBusSubscriber(modid = "taremon_shores")
public final class GameTestSelection {
  @SubscribeEvent
  @SuppressWarnings("unchecked")
  public static void select(ServerAboutToStartEvent event) throws ReflectiveOperationException {
    if (!(event.getServer() instanceof GameTestServer server)) return;
    String requested = System.getProperty("taremon.gameTestCases", "");
    if (requested.isBlank()) return;
    var names = new LinkedHashSet<>(Arrays.asList(requested.toLowerCase(Locale.ROOT).split(",")));
    var field = GameTestServer.class.getDeclaredField("testFunctions");
    field.setAccessible(true);
    var tests = (List<TestFunction>) field.get(server);
    int registered = tests.size();
    var missing = new LinkedHashSet<>(names);
    tests.forEach(t -> missing.remove(t.testName().toLowerCase(Locale.ROOT)));
    if (!missing.isEmpty()) throw new IllegalArgumentException("Unknown GameTest cases: " + missing);
    tests.removeIf(t -> !names.contains(t.testName().toLowerCase(Locale.ROOT)));
    System.out.println("AUDIT_GAME_TEST_SELECTION selected=" + tests.size() + " registered=" + registered);
  }

  @SubscribeEvent
  @SuppressWarnings("unchecked")
  public static void isolate(ServerStartingEvent event) throws ReflectiveOperationException {
    if (!(event.getServer() instanceof GameTestServer server)
        || !Boolean.getBoolean("taremon.gameTestIsolated")) return;
    var field = GameTestServer.class.getDeclaredField("testBatches");
    field.setAccessible(true);
    var batches = (List<GameTestBatch>) field.get(server);
    var isolated = new ArrayList<GameTestBatch>();
    for (var batch : batches) for (var test : batch.gameTestInfos()) {
      long[] started = new long[2];
      isolated.add(new GameTestBatch(batch.name() + "/isolated-" + isolated.size(), List.of(test),
          level -> {
            started[0] = System.nanoTime();
            started[1] = level.getGameTime();
            if (batch.beforeBatchFunction() != null) batch.beforeBatchFunction().accept(level);
          }, level -> {
            try { if (batch.afterBatchFunction() != null) batch.afterBatchFunction().accept(level); }
            finally {
              var result = new com.google.gson.JsonObject();
              result.addProperty("name", test.getTestName());
              result.addProperty("passed", test.hasSucceeded());
              result.addProperty("required", test.isRequired());
              result.addProperty("runMillis", test.getRunTime());
              long worldTicks = level.getGameTime() - started[1];
              double wallSeconds = (System.nanoTime() - started[0]) / 1e9;
              result.addProperty("worldTicks", worldTicks);
              result.addProperty("batchWallSeconds", wallSeconds);
              result.addProperty("observedWorldTicksPerSecond", wallSeconds > 0 ? worldTicks / wallSeconds : 0);
              if (test.getError() != null) result.addProperty("reason", test.getError().getMessage());
              System.out.println("AUDIT_CASE_RESULT " + result);
              cleanup(level);
            }
          }));
    }
    field.set(server, isolated);
    System.out.println("AUDIT_ISOLATED_BATCHES count=" + isolated.size());
  }

  private static void cleanup(ServerLevel level) {
    var entities = new ArrayList<net.minecraft.world.entity.Entity>();
    level.getAllEntities().forEach(entities::add);
    int removed = 0;
    for (var e : entities) if (!(e instanceof ServerPlayer)) { e.discard(); removed++; }
    var data = EcosystemData.get(level);
    int anchors = data.anchors.size();
    for (var a : List.copyOf(data.anchors.values())) data.remove(level, a.pos);
    for (long k : level.getForcedChunks().toLongArray())
      level.setChunkForced(ChunkPos.getX(k), ChunkPos.getZ(k), false);
    System.out.println("AUDIT_FIXTURE_TEARDOWN anchors=" + anchors + " entities=" + removed);
  }
  private GameTestSelection() {}
}

