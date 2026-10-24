package com.taremon.anchorlib.environmentmodule.sky;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.CellKey3D;
import java.util.*;

/** Shares the actual Anchor footprint; no separate circular approximation or environmental grid. */
public final class AnchorSkyBoundary {
  private static final List<double[]> EDGES;

  static {
    var edges = new ArrayList<double[]>();
    for (int i = 0; i < MarineCellGrid.horizontalCount(); i++) {
      long key = MarineCellGrid.keyAtIndex(i);
      int x = CellKey3D.x(key), z = CellKey3D.z(key);
      double X = x * 3, Z = z * 3;
      if (!MarineCellGrid.horizontal(x - 1, z))
        edges.add(new double[] {X - 1.5, Z - 1.5, X - 1.5, Z + 1.5});
      if (!MarineCellGrid.horizontal(x + 1, z))
        edges.add(new double[] {X + 1.5, Z - 1.5, X + 1.5, Z + 1.5});
      if (!MarineCellGrid.horizontal(x, z - 1))
        edges.add(new double[] {X - 1.5, Z - 1.5, X + 1.5, Z - 1.5});
      if (!MarineCellGrid.horizontal(x, z + 1))
        edges.add(new double[] {X - 1.5, Z + 1.5, X + 1.5, Z + 1.5});
    }
    EDGES = List.copyOf(edges);
  }

  public static double outsideDistance(
      com.taremon.anchorlib.environment.AnchorGeometry g, double x, double z) {
    if (g.shape() == com.taremon.anchorlib.environment.AnchorShape.LEGACY_CYLINDER)
      return outsideDistance(x, z);
    double half = g.sideBlocks() / 2.;
    return Math.hypot(Math.max(0, Math.abs(x) - half), Math.max(0, Math.abs(z) - half));
  }

  public static double outsideDistance(double x, double z) {
    if (MarineCellGrid.horizontal((int) Math.floor((x + 1.5) / 3), (int) Math.floor((z + 1.5) / 3)))
      return 0;
    double best = Double.POSITIVE_INFINITY;
    for (var edge : EDGES) {
      double dx = x - Math.max(edge[0], Math.min(edge[2], x)),
          dz = z - Math.max(edge[1], Math.min(edge[3], z));
      best = Math.min(best, dx * dx + dz * dz);
    }
    return Math.sqrt(best);
  }
}
