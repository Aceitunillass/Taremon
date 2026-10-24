package com.taremon.anchorlib.environmentmodule.structure;

import com.taremon.anchorlib.environment.AnchorGeometry;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Bounded dense state IDs, not ecological state. Unknown chunks are -1, never air.
 * Main-thread builder publishes atomically; edits are coalesced until an explicit rebuild. */
public final class StructureSnapshot {
  public interface Access {
    boolean loaded(int x, int z);

    int state(int x, int y, int z);
  }

  private final AnchorGeometry geometry;
  private final int ox, oy, oz, side, min;
  private int[] live, staging;
  private BitSet dirty = new BitSet();
  private BitSet work;
  private int cursor;
  private boolean initialized, building;
  public long reads, rebuilds, revision, buildNanos;
  public int lastReads, lastStepVisits;

  public StructureSnapshot(AnchorGeometry geometry, int ox, int oy, int oz) {
    this.geometry = geometry;
    this.ox = ox;
    this.oy = oy;
    this.oz = oz;
    side = geometry.sideBlocks();
    min = geometry.minBlock();
  }

  public int capacity() {
    return side * side * side;
  }

  public long bytes() {
    return (live == null ? 0 : 4L * live.length)
        + (staging == null ? 0 : 4L * staging.length)
        + dirty.size() / 8L
        + (work == null ? 0 : work.size() / 8L);
  }

  private int index(int x, int y, int z) {
    int X = x - ox - min, Y = y - oy - min, Z = z - oz - min;
    return X < 0
            || Y < 0
            || Z < 0
            || X >= side
            || Y >= side
            || Z >= side
            || !geometry.contains(ox, oy, oz, x + .5, y + .5, z + .5)
        ? -1
        : (Y * side + X) * side + Z;
  }

  public int state(int x, int y, int z) {
    int i = index(x, y, z);
    return live == null || i < 0 ? -1 : live[i];
  }

  public double progress() {
    return initialized && !building ? 1 : building ? (double) cursor / capacity() : 0;
  }

  public boolean initialized() {
    return initialized;
  }

  public boolean building() {
    return building;
  }

  public boolean dirty() {
    return !initialized || !dirty.isEmpty() || building;
  }

  public void changed(int x, int y, int z) {
    int i = index(x, y, z);
    if (i >= 0) dirty.set(i);
  }

  public void invalidateAll() {
    dirty.set(0, capacity());
  }

  public void chunk(int cx, int cz) {
    for (int x = Math.max(ox + min, cx * 16); x < Math.min(ox + min + side, cx * 16 + 16); x++)
      for (int z = Math.max(oz + min, cz * 16); z < Math.min(oz + min + side, cz * 16 + 16); z++)
        for (int y = oy + min; y < oy + min + side; y++) changed(x, y, z);
  }

  /** A documented internal climate mutation has already happened on this same thread. */
  public void patch(int x, int y, int z, int id) {
    int i = index(x, y, z);
    if (i < 0) return;
    if (live != null) live[i] = id;
    if (building || live == null) dirty.set(i);
    revision++;
  }

  public void begin() {
    if (building || !dirty()) return;
    staging = live == null ? new int[capacity()] : live.clone();
    if (live == null) Arrays.fill(staging, -1);
    work = (BitSet) dirty.clone();
    dirty.clear();
    if (!initialized) work.set(0, capacity());
    cursor = 0;
    building = true;
    rebuilds++;
    lastReads = 0;
  }

  public boolean step(Access access, int budget) {
    if (!building) return !dirty();
    long start = System.nanoTime();
    int visits = 0;
    lastStepVisits = 0;
    while (visits++ < budget) {
      int i = work.nextSetBit(cursor);
      if (i < 0) {
        live = staging;
        staging = null;
        work = null;
        initialized = true;
        building = false;
        revision++;
        buildNanos += System.nanoTime() - start;
        return !dirty();
      }
      cursor = i + 1;
      lastStepVisits++;
      int z = oz + min + i % side,
          x = ox + min + (i / side) % side,
          y = oy + min + i / (side * side);
      if (index(x, y, z) < 0) {
        staging[i] = -1;
        continue;
      }
      if (access.loaded(x, z)) {
        staging[i] = access.state(x, y, z);
        reads++;
        lastReads++;
      } else staging[i] = -1;
    }
    buildNanos += System.nanoTime() - start;
    return false;
  }

  public void cancelBuild() {
    if (!building) return;
    dirty.or(work);
    staging = null;
    work = null;
    building = false;
    cursor = 0;
  }

  public void clear() {
    live = staging = null;
    work = null;
    dirty = new BitSet();
    initialized = building = false;
    cursor = 0;
  }
}
