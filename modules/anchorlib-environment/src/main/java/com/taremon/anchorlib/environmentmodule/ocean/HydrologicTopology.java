package com.taremon.anchorlib.environmentmodule.ocean;

import com.taremon.anchorlib.environment.*;
import java.util.Arrays;

/** Exact 27-bit connected-water components, separate from salinity class. Unknown/unloaded water is closed. */
public final class HydrologicTopology {
  private final AnchorGeometry geometry;
  private final AnchorTopology topology;
  private final int[] parent, size, tidal, mask;
  private final boolean[] ocean;

  public HydrologicTopology(AnchorGeometry geometry) {
    this.geometry = geometry;
    topology = AnchorTopology.of(geometry);
    int n = geometry.cellCount();
    parent = new int[n * 27];
    size = new int[n * 27];
    ocean = new boolean[n * 27];
    tidal = new int[n];
    mask = new int[n];
  }

  public int[] tidalMasks() {
    return tidal;
  }

  public void rebuild(int[] water, int[] boundary, int origin) {
    System.arraycopy(water, 0, mask, 0, mask.length);
    Arrays.fill(parent, -1);
    Arrays.fill(size, 0);
    Arrays.fill(ocean, false);
    Arrays.fill(tidal, 0);
    for (int i = 0; i < mask.length; i++)
      for (int bit = 0; bit < 27; bit++)
        if ((mask[i] & (1 << bit)) != 0) {
          int id = i * 27 + bit;
          parent[id] = id;
          size[id] = 1;
        }
    for (int i = 0; i < mask.length; i++)
      for (int y = 0; y < 3; y++)
        for (int x = 0; x < 3; x++)
          for (int z = 0; z < 3; z++) {
            int bit = y * 9 + x * 3 + z, id = i * 27 + bit;
            if (parent[id] < 0) continue;
            join(id, neighbor(i, x + 1, y, z));
            join(id, neighbor(i, x, y + 1, z));
            join(id, neighbor(i, x, y, z + 1));
          }
    int largest = -1;
    for (int id = 0; id < parent.length; id++)
      if (parent[id] == id && (largest < 0 || size[id] > size[largest])) largest = id;
    if (origin == 1 && largest >= 0) ocean[largest] = true;
    if (origin == 0)
      for (int i = 0; i < mask.length; i++) {
        int seeds = boundary[i] & mask[i];
        while (seeds != 0) {
          int bit = Integer.numberOfTrailingZeros(seeds);
          ocean[root(i * 27 + bit)] = true;
          seeds &= seeds - 1;
        }
      }
    for (int i = 0; i < mask.length; i++) {
      int bits = mask[i];
      while (bits != 0) {
        int bit = Integer.numberOfTrailingZeros(bits);
        if (ocean[root(i * 27 + bit)]) tidal[i] |= 1 << bit;
        bits &= bits - 1;
      }
    }
  }

  private int neighbor(int i, int x, int y, int z) {
    if (x >= 3) {
      i = topology.neighbor(i, 1);
      x = 0;
    } else if (y >= 3) {
      i = topology.neighbor(i, 3);
      y = 0;
    } else if (z >= 3) {
      i = topology.neighbor(i, 5);
      z = 0;
    }
    if (i < 0) return -1;
    return i * 27 + y * 9 + x * 3 + z;
  }

  private int root(int i) {
    int r = i;
    while (parent[r] != r) r = parent[r];
    while (i != r) {
      int next = parent[i];
      parent[i] = r;
      i = next;
    }
    return r;
  }

  private void join(int a, int b) {
    if (b < 0 || parent[b] < 0) return;
    int x = root(a), y = root(b);
    if (x == y) return;
    if (size[x] < size[y]) {
      int t = x;
      x = y;
      y = t;
    }
    parent[y] = x;
    size[x] += size[y];
  }
}
