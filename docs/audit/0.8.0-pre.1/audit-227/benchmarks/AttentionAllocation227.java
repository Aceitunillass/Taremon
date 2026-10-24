package com.taremon.anchorlib.biology.ai;

import java.lang.management.ManagementFactory;
import java.util.*;

/** Standalone allocation microbenchmark. Not an FPS measurement or a functional test. */
public final class AttentionAllocation227 {
  private static volatile Object sink;
  private static final UUID ID = new UUID(12, 34);
  private static List<Integer> input;

  private static void run(boolean optimized, int count) {
    for (int i = 0; i < count; i++) {
      sink = optimized
          ? LocalAttention.select(input, ID, i, n -> n % 5, n -> n, n -> n % 7 != 0)
          : ReferenceLocalAttention227.select(input, ID, i, n -> n % 5, n -> n, n -> n % 7 != 0);
    }
  }

  public static void main(String[] args) {
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    if (!bean.isThreadAllocatedMemorySupported()) throw new IllegalStateException("Allocation counter unavailable");
    bean.setThreadAllocatedMemoryEnabled(true);
    long thread = Thread.currentThread().threadId();
    System.out.println("candidates,round,old_bytes_per_query,new_bytes_per_query,saved_bytes_per_query");
    for (int size : new int[] {0, 16, 64, 128, 512}) {
      input = new ArrayList<>();
      for (int i = 0; i < size; i++) input.add(i);
      run(false, 15000);
      run(true, 15000);
      for (int round = 0; round < 5; round++) {
        double[] allocations = new double[2];
        for (int step = 0; step < 2; step++) {
          int version = (round + step) % 2;
          long before = bean.getThreadAllocatedBytes(thread);
          run(version == 1, 10000);
          allocations[version] = (bean.getThreadAllocatedBytes(thread) - before) / 10000.;
        }
        System.out.printf(Locale.ROOT, "%d,%d,%.3f,%.3f,%.3f%n", size, round,
            allocations[0], allocations[1], allocations[0] - allocations[1]);
      }
    }
  }
}
