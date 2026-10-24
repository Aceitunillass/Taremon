package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** Local impact fracture driven by vanilla accumulated fall distance, using the shared mask. */
public final class ShellImpact {
  private ShellImpact() {}

  public static List<Integer> fracture(
      String kind, ShellVoxelState mask, int step, float distance) {
    if (!Float.isFinite(distance) || distance <= 3 || step <= 0) return List.of();
    int budget = Math.min(step / 3, Math.max(1, (int) Math.ceil((distance - 3) * step * .025)));
    return ShellGeometry.voxels(kind).stream()
        .filter(v -> !v.pearl() && mask.present(v.index(), step))
        .sorted(
            Comparator.comparingDouble((ShellGeometry.Voxel v) -> v.y())
                .reversed()
                .thenComparingInt(ShellGeometry.Voxel::index))
        .limit(budget)
        .map(ShellGeometry.Voxel::index)
        .toList();
  }
}
