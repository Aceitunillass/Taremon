package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.nio.file.*;

class AlgalCost050Test {
  private static volatile double sink;

  @Test
  void compareOldPixelQuadsWithNativeTexturedFronds() throws Exception {
    var bean =
        (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    var csv =
        new StringBuilder(
            "implementation,sample,operations,cpu_ns,allocated_bytes,quads_per_plant\n");
    for (int mode = 0; mode < 2; mode++)
      for (int sample = -2; sample < 5; sample++) {
        int[] count = {0};
        double[] sum = {0};
        BiologyVisuals.Quad out =
            (g, c, t, m, x, u) -> {
              count[0]++;
              sum[0] += x[0] + c * .00000001 + u[0];
            };
        long alloc = bean.getThreadAllocatedBytes(Thread.currentThread().threadId()),
            cpu = bean.getCurrentThreadCpuTime();
        int n = 2000;
        for (int i = 0; i < n; i++) {
          var o =
              new BiologyNetwork.Individual(
                  new UUID(1, i),
                  (byte) 0,
                  7,
                  0,
                  0,
                  0,
                  (byte) 1,
                  1,
                  1,
                  (byte) 3,
                  1,
                  (byte) (1 + i % 2));
          if (mode == 0) ReferenceAlgalGeometry040.emit(o, out);
          else AlgalGeometry.emit(o, out);
        }
        cpu = bean.getCurrentThreadCpuTime() - cpu;
        alloc = bean.getThreadAllocatedBytes(Thread.currentThread().threadId()) - alloc;
        sink = sum[0];
        if (sample >= 0)
          csv.append(
              mode
                  + ","
                  + sample
                  + ","
                  + n
                  + ","
                  + cpu
                  + ","
                  + alloc
                  + ","
                  + count[0] / (double) n
                  + "\n");
        if (mode == 1) assertEquals(n * 3, count[0]);
        else assertTrue(count[0] > n * 100);
      }
    var output = Path.of("build/validation/algae050");
    Files.createDirectories(output);
    Files.writeString(output.resolve("geometry-cost.csv"), csv);
  }
}
