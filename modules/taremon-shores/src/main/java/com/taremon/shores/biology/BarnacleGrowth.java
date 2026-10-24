package com.taremon.shores.biology;

import java.util.*;

/** Native-grid frontier budding; deterministic per colony, not a fixed world lattice. */
public final class BarnacleGrowth {
  private BarnacleGrowth() {}

  public static List<CnidarianColonyShape.PolypNode> candidates(
      List<CnidarianColonyShape.PolypNode> nodes, long seed) {
    if (nodes.isEmpty()) return List.of();
    var out = new ArrayList<CnidarianColonyShape.PolypNode>();
    var random = new Random(seed ^ Long.rotateLeft(nodes.size() * 0x9e3779b97f4a7c15L, 17));
    for (int i = 0; i < 32; i++) {
      var parent = nodes.get(random.nextInt(nodes.size()));
      double angle = random.nextDouble() * Math.PI * 2;
      int distance = 8 + random.nextInt(6);
      int x = parent.dx16() + (int) Math.round(Math.cos(angle) * distance),
          z = parent.dz16() + (int) Math.round(Math.sin(angle) * distance);
      if (x * x + z * z > 28 * 28) continue;
      var node = new CnidarianColonyShape.PolypNode(x, parent.dy16(), z, random.nextInt(4), 0);
      if (!out.contains(node)) out.add(node);
    }
    return List.copyOf(out);
  }

  /** Bud and maturation already pay .03 and .06 into body; use their relative tissue weights. */
  public static double fraction(List<CnidarianColonyShape.PolypNode> nodes, int index) {
    double total = nodes.stream().mapToDouble(n -> .03 + .06 * n.maturity()).sum();
    return (.03 + .06 * nodes.get(index).maturity()) / total;
  }
}
