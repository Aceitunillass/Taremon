package com.taremon.anchorlib.overlay.client;

import java.nio.file.*;
import java.util.Locale;

/** CPU instrumentation. Does not label CPU duration as GPU time or Minecraft FPS improvement. */
public final class OverlayRenderStats {
  public long frames, rebuilds, indexUploads, uploadedBytes;
  public int faces, vertices, drawCalls, visibleRegions;
  public double cpuMs, buildMs, sortMs, uploadMs;
  private long allocationStart = -1;
  private static final java.lang.management.ThreadMXBean THREADS =
      java.lang.management.ManagementFactory.getThreadMXBean();
  private static final java.util.List<java.lang.management.GarbageCollectorMXBean> GC =
      java.lang.management.ManagementFactory.getGarbageCollectorMXBeans();

  private static long allocated() {
    return THREADS instanceof com.sun.management.ThreadMXBean b
            && b.isThreadAllocatedMemorySupported()
        ? b.getThreadAllocatedBytes(Thread.currentThread().threadId())
        : -1;
  }

  public void beginFrame() {
    allocationStart = recording() ? allocated() : -1;
  }

  private long recordingStart;
  private int samples;
  private final StringBuilder recording = new StringBuilder();
  public String lastFile = "";

  public boolean recording() {
    return recordingStart != 0;
  }

  public void toggle() {
    if (recording()) finish();
    else {
      recording.setLength(0);
      recording.append(
          "elapsed_s,minecraft_reported_fps,minecraft_frame_ms,overlay_allocated_bytes,gc_collections,overlay_cpu_ms,build_ms,sort_ms,upload_ms,faces,vertices,draw_calls,regions,total_rebuilds,total_index_uploads,total_upload_bytes\n");
      recordingStart = System.nanoTime();
      samples = 0;
    }
  }

  public void sample(int fps, long frameNs) {
    if (!recording()) return;
    double age = (System.nanoTime() - recordingStart) / 1e9;
    if (age <= 30 && samples < 8192) {
      long bytes = allocated(), collections = 0;
      for (var gc : GC) collections += Math.max(0, gc.getCollectionCount());
      recording.append(
          String.format(
              Locale.ROOT,
              "%.6f,%d,%.6f,%d,%d,%.6f,%.6f,%.6f,%.6f,%d,%d,%d,%d,%d,%d,%d\n",
              age,
              fps,
              frameNs / 1e6,
              allocationStart < 0 || bytes < 0 ? -1 : bytes - allocationStart,
              collections,
              cpuMs,
              buildMs,
              sortMs,
              uploadMs,
              faces,
              vertices,
              drawCalls,
              visibleRegions,
              rebuilds,
              indexUploads,
              uploadedBytes));
      samples++;
    } else finish();
  }

  private void finish() {
    recordingStart = 0;
    try {
      var dir = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("logs/anchorlib-overlay");
      Files.createDirectories(dir);
      var path = dir.resolve("overlay-" + System.currentTimeMillis() + ".csv");
      Files.writeString(path, recording);
      lastFile = path.getFileName().toString();
    } catch (Exception e) {
      com.mojang.logging.LogUtils.getLogger().warn("Could not save overlay profile", e);
    }
    recording.setLength(0);
  }
}
