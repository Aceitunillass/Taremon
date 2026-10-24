package com.taremon.shores.biology;

import java.util.*;

/** GAMEPLAY COMPOSITE: subsubstrate gastrovascular stolons, not literal actiniarian roots. */
public final class AnemoneStolons {
  private AnemoneStolons() {}

  public static List<CnidarianColonyShape.Voxel> generate(
      List<CnidarianColonyShape.PolypNode> nodes, long seed) {
    var cells = new LinkedHashSet<CnidarianColonyShape.Voxel>();
    for (var node : nodes) {
      int x = 0, z = 0, step = 0;
      cells.add(new CnidarianColonyShape.Voxel(0, -2, 0));
      while (x != node.dx16() || z != node.dz16()) {
        boolean alongX =
            x != node.dx16()
                && (z == node.dz16()
                    || Math.floorMod(seed + step * 31 + node.dx16() * 7 + node.dz16(), 3) != 0);
        if (alongX) x += Integer.signum(node.dx16() - x);
        else z += Integer.signum(node.dz16() - z);
        cells.add(new CnidarianColonyShape.Voxel(x, -2, z));
        step++;
      }
    }
    return List.copyOf(cells);
  }

  /** Native one-pixel vertical sheets join every body base to its horizontal root endpoint. */
  public static List<float[]> connections(List<CnidarianColonyShape.PolypNode> nodes) {
    var out = new ArrayList<float[]>();
    for (var n : nodes) {
      float x = n.dx16() / 16f, z = (n.dz16() + .5f) / 16f, d = 1 / 16f;
      for (int y = -2; y < n.dy16(); y++) {
        float Y = y / 16f;
        out.add(new float[] {x, Y, z, x + d, Y, z, x + d, Y + d, z, x, Y + d, z});
      }
    }
    return out;
  }

  /** Weight only solid body/crown voxels; zero-thickness tentacles do not invent tissue volume. */
  public static double weight(CnidarianColonyShape.PolypNode n, int size) {
    if (n.maturity() < .5) return 12;
    return switch (size) {
      case 2 -> 972;
      case 1 -> 380;
      default -> 100;
    };
  }

  public static double fraction(List<CnidarianColonyShape.PolypNode> nodes, int index, int size) {
    double total = nodes.stream().mapToDouble(n -> weight(n, size)).sum();
    return weight(nodes.get(index), size) / total;
  }
}
