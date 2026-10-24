package com.taremon.anchorlib.environmentmodule.field;

import java.util.Arrays;

/** Bounded connected-component analysis of one cached 3x3 water stack.
 * Selects the body intersecting the queried 3D cell; disconnected puddles cannot
 * steal a flooded cave's surface. Falling water can connect water, but is not a surface vote.
 */
public final class DominantWaterBody {
  private final int minY, height;
  private final int[] component;
  private final WaterBodyProfile[] profiles;
  private final WaterBodyProfile[] byCellMin;

  public DominantWaterBody(
      int minY,
      int height,
      boolean[] water,
      boolean[] source,
      boolean[] airAbove,
      boolean[] exposed) {
    int size = height * 9;
    if (height < 1
        || height > 512
        || water.length != size
        || source.length != size
        || airAbove.length != size
        || exposed.length != size)
      throw new IllegalArgumentException("Invalid bounded water stack");
    this.minY = minY;
    this.height = height;
    component = new int[size];
    Arrays.fill(component, -1);
    profiles = new WaterBodyProfile[size];
    int[] queue = new int[size];
    int id = 0;
    for (int start = 0; start < size; start++)
      if (water[start] && component[start] < 0) {
        int tail = 1, head = 0, volume = 0, surfaces = 0, open = 0, flowing = 0;
        int[] votes = new int[height];
        queue[0] = start;
        component[start] = id;
        while (head < tail) {
          int index = queue[head++], y = index / 9, x = index % 9 / 3, z = index % 3;
          volume++;
          if (!source[index]) flowing++;
          if (source[index] && airAbove[index]) {
            votes[y]++;
            surfaces++;
            if (exposed[index]) open++;
          }
          for (int axis = 0; axis < 3; axis++)
            for (int sign = -1; sign <= 1; sign += 2) {
              int nx = x + (axis == 0 ? sign : 0),
                  ny = y + (axis == 1 ? sign : 0),
                  nz = z + (axis == 2 ? sign : 0);
              if (nx < 0 || nx > 2 || ny < 0 || ny >= height || nz < 0 || nz > 2) continue;
              int next = ny * 9 + nx * 3 + nz;
              if (water[next] && component[next] < 0) {
                component[next] = id;
                queue[tail++] = next;
              }
            }
        }
        int best = -1;
        for (int y = 0; y < height; y++)
          if (votes[y] > 0 && (best < 0 || votes[y] > votes[best])) best = y;
        profiles[id++] =
            best < 0
                ? WaterBodyProfile.UNKNOWN
                : new WaterBodyProfile(
                    minY + best + 1,
                    Math.max(1, volume / (double) surfaces),
                    open / (double) surfaces,
                    Math.min(1, flowing / (double) volume));
      }
    // Geometry is immutable between invalidations: count each bounded window once, retaining
    // first-component tie semantics.
    byCellMin = new WaterBodyProfile[height + 2];
    int[] counts = new int[size];
    for (int row = -2; row < height; row++) {
      int from = Math.max(0, row) * 9, to = Math.min(height, row + 3) * 9;
      for (int i = from; i < to; i++) if (component[i] >= 0) counts[component[i]]++;
      int best = -1, bestCount = 0;
      for (int i = from; i < to; i++) {
        int componentId = component[i];
        if (componentId >= 0 && counts[componentId] > bestCount) {
          best = componentId;
          bestCount = counts[componentId];
        }
      }
      byCellMin[row + 2] = best < 0 ? WaterBodyProfile.UNKNOWN : profiles[best];
      for (int i = from; i < to; i++) if (component[i] >= 0) counts[component[i]] = 0;
    }
  }

  public WaterBodyProfile at(int cellMinY) {
    long row = (long) cellMinY - minY;
    return row < -2 || row >= height ? WaterBodyProfile.UNKNOWN : byCellMin[(int) row + 2];
  }
}
