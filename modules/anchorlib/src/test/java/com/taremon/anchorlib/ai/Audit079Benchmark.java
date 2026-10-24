package com.taremon.anchorlib.ai;

import java.lang.management.ManagementFactory;
import java.util.*;

/** Repeatable microbenchmark; no world, GPU or FPS claims. Run on the same VM for both versions. */
public final class Audit079Benchmark {
  static volatile double sink;
  static final UUID id = new UUID(79, 1);
  static final TargetKey key = TargetKey.parse("cell:1");

  static void jitter(int n) {
    double s = 0;
    for (int i = 0; i < n; i++) s += UtilityEngine.ambientJitter(id, i, "EXPLORE", key);
    sink = s;
  }

  static void neighbors(SpatialIndex<String> index, int n) {
    double s = 0;
    for (int i = 0; i < n; i++) s += index.query((i % 3) * .1, 0, 0, 8, 16, v -> true).size();
    sink = s;
  }

  static void measure(String label, Runnable task) {
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    long thread = Thread.currentThread().threadId();
    long alloc = bean.getThreadAllocatedBytes(thread), time = System.nanoTime();
    task.run();
    long elapsed = System.nanoTime() - time, bytes = bean.getThreadAllocatedBytes(thread) - alloc;
    System.out.println(
        label + " ns=" + elapsed + " allocated_bytes=" + bytes + " checksum=" + sink);
  }

  public static void main(String[] args) {
    var index = new SpatialIndex<String>(4);
    var rng = new Random(79);
    for (int i = 0; i < 3000; i++)
      index.update(
          new UUID(rng.nextLong(), rng.nextLong()),
          rng.nextDouble() * 6 - 3,
          rng.nextDouble() * 6 - 3,
          rng.nextDouble() * 6 - 3,
          "v" + i);
    for (int i = 0; i < 3; i++) {
      jitter(200000);
      neighbors(index, 100);
    }
    for (int i = 0; i < 5; i++) {
      measure("jitter_1000000", () -> jitter(1000000));
      measure("neighbors_3000_k16_q300", () -> neighbors(index, 300));
    }
  }
}
