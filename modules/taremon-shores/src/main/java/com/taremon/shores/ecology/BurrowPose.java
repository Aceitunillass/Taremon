package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** The entity stays collision-supported at sediment surface; only its body/shell pose is buried. */
public final class BurrowPose {
  private static final Map<String, Double> HEIGHTS = new java.util.concurrent.ConcurrentHashMap<>();

  /** Shell-less larvae must not request the nonexistent resource "baby_". */
  public static double bodyDepth(String shell, boolean baby, double bodyHeight) {
    return depth(shell == null || shell.isBlank() ? shell : baby ? "baby_" + shell : shell, bodyHeight);
  }

  public static double depth(String shell, double bodyHeight) {
    if (shell == null || shell.isBlank()) return bodyHeight + 1.0 / 16;
    double height = HEIGHTS.computeIfAbsent(
            shell,
            k ->
                ShellGeometry.voxels(k).stream()
                    .filter(v -> !v.pearl())
                    .mapToDouble(v -> v.y() + 1.0 / 16)
                    .max()
                    .orElse(Double.NaN));
    if (Double.isNaN(height)) return bodyHeight + 1.0 / 16;
    return height + Math.max(2.0 / 16, bodyHeight * .05);
  }

  public static boolean buried(String state) {
    return Set.of("BURROWING", "BURIED", "BURIED_FILTERING", "BURIED_REST").contains(state);
  }

  public static double cirriOffset(String state, double depth, double scale) {
    return state.equals("BURIED_FILTERING") ? depth * 16 / scale : 0;
  }

  /** Native bivalve cirri are vertical at zero rotation (the filtering clip tilts them 90 degrees). */
  public static float cirriRotation(String state, float animatedX) {
    return state.equals("BURIED_FILTERING") ? 0 : animatedX;
  }

  /** Put the cirri pivot on sediment, compensating root pivot .5 and parent pivot 1.5 pixels. */
  public static double surfaceCirriY(double depth, double bodyScale, double parentY, double bodyY) {
    return depth * 16 / (bodyScale * parentY) - (bodyY * 16 + .5) / parentY - 1;
  }

  public static double babySurfaceCirriY(double depth) {
    return depth * 16 + 1;
  }

  private BurrowPose() {}
}
