import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.biology.ai.AdaptiveExperience;
import java.util.UUID;
import java.lang.management.ManagementFactory;

public final class GridQueryProbe {
  static volatile long sink;

  public static void main(String[] args) {
    var grid =
        new MarineCellGrid(
            new GridScope("test:w", new UUID(1, 2)), 0, 97, 0, AnchorGeometry.CUBE_75);
    var brain = new AdaptiveExperience();
    var id = new UUID(1, 2);
    brain.scope(id);
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    long thread = Thread.currentThread().threadId();
    System.out.print("{\"java\":\"" + System.getProperty("java.version") + "\",\"cases\":{");
    for (int mode = 0; mode < 3; mode++) {
      for (int i = 0; i < 10000; i++) run(mode, grid, brain, id, i);
      long cpu = bean.getCurrentThreadCpuTime(), bytes = bean.getThreadAllocatedBytes(thread);
      int count = 100000;
      for (int i = 0; i < count; i++) run(mode, grid, brain, id, i);
      double ns = (bean.getCurrentThreadCpuTime() - cpu) / (double) count,
          allocated = (bean.getThreadAllocatedBytes(thread) - bytes) / (double) count;
      if (mode > 0) System.out.print(",");
      System.out.print(
          "\""
              + new String[] {"nearGrid", "farWorld", "sameAnchor"}[mode]
              + "\":{\"cpuNsPerOp\":"
              + ns
              + ",\"allocatedBytesPerOp\":"
              + allocated
              + "}");
    }
    System.out.println("}}");
  }

  static void run(int mode, MarineCellGrid grid, AdaptiveExperience brain, UUID id, int i) {
    if (mode == 2) brain.scope(id);
    else if (grid.containsWorld(mode == 0 ? (i % 60 - 30) : 6000000 + i % 60, 97, .5)) sink++;
  }
}
