package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.commands.Commands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.nio.file.*;
import java.util.*;
import java.lang.management.*;
import org.lwjgl.opengl.*;

/** Opt-in client diagnostics only. Default NORMAL/optimized never pauses a world or modifies server data. */
@EventBusSubscriber(modid = "anchorlib_environment", value = Dist.CLIENT)
public final class WaveDiagnostics {
  public enum Mode {
    NORMAL,
    RENDER_OFF,
    GEOMETRY_OFF,
    DRAW_OFF,
    PHYSICS_OFF
  }

  public static Mode mode = Mode.NORMAL;
  public static boolean optimized = true;
  public static long mathNs,
      fieldNs,
      geometryNs,
      sortNs,
      uploadNs,
      drawNs,
      scanNs,
      worldRequests,
      worldReads,
      vertexBytes,
      indexBytes;
  public static int blocks, quads, draws, rebuilds, regenerated, reused, culled;
  private static long start, frameStart, allocationStart;
  private static int frames;
  private static final StringBuilder csv = new StringBuilder();
  private static final java.lang.management.ThreadMXBean threads =
      ManagementFactory.getThreadMXBean();
  private static final List<GarbageCollectorMXBean> collectors =
      ManagementFactory.getGarbageCollectorMXBeans();
  private static final int RING = 8;
  private static final int[] queries = new int[RING * 2];
  private static final boolean[] pending = new boolean[RING];
  private static int current = -1, cursor;
  private static long gpuNs = -1;
  private static boolean gpuSupported;

  private WaveDiagnostics() {}

  @SubscribeEvent
  public static void commands(RegisterClientCommandsEvent e) {
    var root = Commands.literal("taremon_waves");
    root.then(
        Commands.literal("mode")
            .then(
                Commands.argument("value", StringArgumentType.word())
                    .suggests(
                        (c, b) -> {
                          for (var m : Mode.values()) b.suggest(m.name().toLowerCase(Locale.ROOT));
                          return b.buildFuture();
                        })
                    .executes(
                        c -> {
                          try {
                            mode =
                                Mode.valueOf(
                                    StringArgumentType.getString(c, "value")
                                        .toUpperCase(Locale.ROOT));
                            WaveRenderer.invalidateGeometry();
                            return tell("Wave diagnostic mode: " + mode);
                          } catch (IllegalArgumentException ex) {
                            return tell(
                                "Modes: normal, render_off, geometry_off, draw_off, physics_off");
                          }
                        })));
    root.then(
        Commands.literal("pipeline")
            .then(
                Commands.argument("value", StringArgumentType.word())
                    .suggests((c, b) -> b.suggest("original").suggest("optimized").buildFuture())
                    .executes(
                        c -> {
                          String v = StringArgumentType.getString(c, "value");
                          if (!v.equals("original") && !v.equals("optimized"))
                            return tell("Pipelines: original, optimized");
                          optimized = v.equals("optimized");
                          WaveRenderer.invalidateGeometry();
                          return tell("Wave pipeline: " + v);
                        })));
    root.then(
        Commands.literal("capture")
            .executes(
                c -> {
                  if (recording()) {
                    finish();
                    return 1;
                  }
                  start = System.nanoTime();
                  frames = 0;
                  csv.setLength(0);
                  csv.append(
                      "elapsed_s,mode,pipeline,fps,frame_ms,wave_cpu_ms,scan_cpu_ms,field_cpu_ms,wave_math_cpu_ms,geometry_cpu_ms,sort_cpu_ms,upload_cpu_ms,draw_cpu_ms,draw_gpu_ms,allocated_bytes,gc_collections,surface_blocks,quads,draw_calls,rebuilds,changed_blocks,reused_blocks,world_requests,world_reads,vertex_upload_bytes,index_upload_bytes,frustum_culled\n");
                  return tell(
                      "Recording Tidal Moon for 30 seconds. Repeat each diagnostic in the same scene.");
                }));
    root.then(Commands.literal("structure").executes(c -> tell(WaveRenderer.structuralStatus())));
    root.then(
        Commands.literal("status")
            .executes(
                c ->
                    tell(
                        "Tidal Moon "
                            + mode
                            + " / "
                            + (optimized ? "optimized" : "original")
                            + "; blocks="
                            + blocks
                            + ", quads="
                            + quads
                            + ", draws="
                            + draws
                            + ". GPU timing is wave draw only; -1 means unavailable/pending.")));
    root.then(
        Commands.literal("reset")
            .executes(
                c -> {
                  if (recording()) finish();
                  mode = Mode.NORMAL;
                  optimized = true;
                  WaveRenderer.invalidateGeometry();
                  return tell(
                      "Normal optimized waves restored. Server physics was never modified.");
                }));
    e.getDispatcher().register(root);
  }

  private static int tell(String text) {
    var p = Minecraft.getInstance().player;
    if (p != null) p.displayClientMessage(Component.literal(text), false);
    return 1;
  }

  public static boolean recording() {
    return start != 0;
  }

  private static long allocated() {
    return threads instanceof com.sun.management.ThreadMXBean b
            && b.isThreadAllocatedMemorySupported()
        ? b.getThreadAllocatedBytes(Thread.currentThread().threadId())
        : -1;
  }

  public static void beginFrame() {
    mathNs = fieldNs = geometryNs = sortNs = uploadNs = drawNs = 0;
    blocks = quads = draws = rebuilds = regenerated = reused = culled = 0;
    vertexBytes = indexBytes = worldRequests = worldReads = 0;
    frameStart = System.nanoTime();
    allocationStart = recording() ? allocated() : -1;
    if (recording()) pollGpu();
  }

  public static void gpuBegin() {
    if (!recording()) return;
    var caps = GL.getCapabilities();
    gpuSupported = caps.OpenGL33 || caps.GL_ARB_timer_query;
    if (!gpuSupported || pending[cursor]) return;
    current = cursor;
    if (queries[current * 2] == 0) {
      queries[current * 2] = GL15.glGenQueries();
      queries[current * 2 + 1] = GL15.glGenQueries();
    }
    GL33.glQueryCounter(queries[current * 2], GL33.GL_TIMESTAMP);
  }

  public static void gpuEnd() {
    if (current < 0) return;
    GL33.glQueryCounter(queries[current * 2 + 1], GL33.GL_TIMESTAMP);
    pending[current] = true;
    cursor = (current + 1) % RING;
    current = -1;
  }

  private static void pollGpu() {
    gpuNs = -1;
    for (int i = 0; i < RING; i++)
      if (pending[i]
          && GL15.glGetQueryObjecti(queries[i * 2 + 1], GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
        long a = GL33.glGetQueryObjectui64(queries[i * 2], GL15.GL_QUERY_RESULT),
            b = GL33.glGetQueryObjectui64(queries[i * 2 + 1], GL15.GL_QUERY_RESULT);
        gpuNs = b - a;
        pending[i] = false;
      }
  }

  public static void endFrame() {
    if (!recording()) return;
    double age = (System.nanoTime() - start) / 1e9;
    var mc = Minecraft.getInstance();
    long bytes = allocated(), gc = 0;
    for (var c : collectors) gc += Math.max(0, c.getCollectionCount());
    csv.append(
        formatRow(
            age,
            mc.getFps(),
            mc.getFrameTimeNs(),
            System.nanoTime() - frameStart,
            allocationStart < 0 || bytes < 0 ? -1 : bytes - allocationStart,
            gc));
    scanNs = 0;
    if (age >= 30 || ++frames >= 16384) finish();
  }

  static String formatRow(double age, int fps, long frame, long cpu, long bytes, long gc) {
    return String.format(
        Locale.ROOT,
        "%.6f,%s,%s,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d\n",
        age,
        mode,
        optimized ? "optimized" : "original",
        fps,
        frame / 1e6,
        cpu / 1e6,
        scanNs / 1e6,
        fieldNs / 1e6,
        mathNs / 1e6,
        geometryNs / 1e6,
        sortNs / 1e6,
        uploadNs / 1e6,
        drawNs / 1e6,
        gpuNs < 0 ? -1 : gpuNs / 1e6,
        bytes,
        gc,
        blocks,
        quads,
        draws,
        rebuilds,
        regenerated,
        reused,
        worldRequests,
        worldReads,
        vertexBytes,
        indexBytes,
        culled);
  }

  private static void finish() {
    start = 0;
    try {
      Path dir = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("logs/taremon-waves");
      Files.createDirectories(dir);
      Path p = dir.resolve("waves-" + System.currentTimeMillis() + ".csv");
      Files.writeString(p, csv);
      tell("Wave capture saved: " + p.getFileName() + " in logs/taremon-waves.");
    } catch (Exception ex) {
      com.mojang.logging.LogUtils.getLogger().warn("Cannot save wave diagnostics", ex);
    }
    csv.setLength(0);
    releaseGpu();
  }

  public static void releaseGpu() {
    int[] retired = queries.clone();
    Arrays.fill(queries, 0);
    if (Arrays.stream(retired).anyMatch(id -> id != 0))
      RenderResources.release(() -> {
        for (int id : retired) if (id != 0) GL15.glDeleteQueries(id);
      });
    Arrays.fill(pending, false);
    current = -1;
    cursor = 0;
    gpuNs = -1;
  }

  public static void clear() {
    if (recording()) finish();
    else releaseGpu();
    mode = Mode.NORMAL;
    optimized = true;
  }
}
