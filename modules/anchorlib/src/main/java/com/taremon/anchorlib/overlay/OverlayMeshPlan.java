package com.taremon.anchorlib.overlay;

import com.taremon.anchorlib.environment.CellKey3D;
import it.unimi.dsi.fastutil.ints.*;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;

/** Bounded CPU plan and per-region revisions. No world access, clock, ecology or GL. */
public final class OverlayMeshPlan {
  public static final int REGION_CELLS = 8;

  public static final class Region {
    public final int id;
    public final int x, y, z, size;
    private final IntOpenHashSet members = new IntOpenHashSet();
    private int[] cells = new int[0];
    private boolean membershipDirty;
    public long revision;

    private Region(int id, int x, int y, int z, int size) {
      this.id = id;
      this.x = x;
      this.y = y;
      this.z = z;
      this.size = size;
    }

    private void add(int i) {
      if (members.add(i)) membershipDirty = true;
    }

    private void remove(int i) {
      if (members.remove(i)) membershipDirty = true;
    }

    public int[] cells() {
      if (membershipDirty) {
        cells = members.toIntArray();
        Arrays.sort(cells);
        membershipDirty = false;
      }
      return cells;
    }

    public double centerX() {
      return x + size * .5;
    }

    public double centerY() {
      return y + size * .5;
    }

    public double centerZ() {
      return z + size * .5;
    }
  }

  private final ClientOverlayCache cache;
  private final OverlayGeometry shape;
  private final boolean blocks, arrows;
  private final int size, count;
  private final int[] base, rgba, faces, regionOf, neighbors, lut, arrowQuality;
  private final ArrayList<Region> regions = new ArrayList<>();
  private final Long2IntOpenHashMap regionIds = new Long2IntOpenHashMap();
  private final BitSet active = new BitSet(), near = new BitSet(), dirty = new BitSet();
  private OverlayView view;
  private double cx = Double.NaN, cy, cz;
  private long serial = -1;
  public long updates;
  public int facesCount;

  public OverlayMeshPlan(ClientOverlayCache cache) {
    this.cache = cache;
    shape = cache.geometry();
    blocks = cache.blocks() != null;
    arrows = cache.vectors() != null;
    size = shape.cellSize();
    count = blocks ? shape.box().count() : shape.count();
    base = new int[count];
    arrowQuality = new int[count];
    rgba = new int[count];
    faces = new int[count];
    regionOf = new int[count];
    Arrays.fill(regionOf, -1);
    regionIds.defaultReturnValue(-1);
    if (blocks) {
      neighbors = null;
      lut = null;
    } else {
      neighbors = new int[count * 6];
      var ids = new Long2IntOpenHashMap(count);
      ids.defaultReturnValue(-1);
      for (int i = 0; i < count; i++) ids.put(shape.key(i), i);
      for (int i = 0; i < count; i++) {
        long k = shape.key(i);
        for (int f = 0; f < 6; f++)
          neighbors[i * 6 + f] = ids.get(CellKey3D.neighbor(k, f / 2, f % 2 == 0 ? -1 : 1));
        assign(i);
      }
      int precision =
          arrows
              ? 16
              : ((ScalarMetric<?>) cache.registry().metric(cache.selection().metric())).precision();
      lut = new int[1 << precision];
      for (int q = 0; q < lut.length; q++)
        lut[q] =
            arrows
                ? 0xdc000000
                    | ((VectorMetric<?>) cache.registry().metric(cache.selection().metric()))
                            .gradient()
                            .color(q / 65535.)
                        & 0xffffff
                : ((ScalarMetric<?>) cache.registry().metric(cache.selection().metric()))
                    .quantizedRgba(q);
    }
  }

  public OverlayGeometry shape() {
    return shape;
  }

  public boolean arrows() {
    return arrows;
  }

  public List<Region> regions() {
    return regions;
  }

  public boolean active(int i) {
    return active.get(i);
  }

  public int rgba(int i) {
    return rgba[i];
  }

  public int mask(int i) {
    return faces[i];
  }

  public int count() {
    return count;
  }

  public int x(int i) {
    return blocks ? shape.box().x(i) : CellKey3D.x(shape.key(i));
  }

  public int y(int i) {
    return blocks ? shape.box().y(i) : CellKey3D.y(shape.key(i));
  }

  public int z(int i) {
    return blocks ? shape.box().z(i) : CellKey3D.z(shape.key(i));
  }

  private int neighbor(int i, int f) {
    return blocks
        ? shape
            .box()
            .index(
                x(i) + (f == 0 ? -1 : f == 1 ? 1 : 0),
                y(i) + (f == 2 ? -1 : f == 3 ? 1 : 0),
                z(i) + (f == 4 ? -1 : f == 5 ? 1 : 0))
        : neighbors[i * 6 + f];
  }

  private void assign(int i) {
    int rx = Math.floorDiv(x(i), REGION_CELLS),
        ry = Math.floorDiv(y(i), REGION_CELLS),
        rz = Math.floorDiv(z(i), REGION_CELLS);
    long k = CellKey3D.pack(rx, ry, rz);
    int r = regionIds.get(k);
    if (r < 0) {
      r = regions.size();
      regionIds.put(k, r);
      regions.add(
          new Region(
              r,
              rx * REGION_CELLS * size,
              ry * REGION_CELLS * size,
              rz * REGION_CELLS * size,
              REGION_CELLS * size));
    }
    regionOf[i] = r;
    regions.get(r).add(i);
  }

  private int sourceColor(int i) {
    if (blocks) return cache.categoricalColor(cache.blocks().mask(i));
    if (arrows)
      return cache.vectors().available(i)
          ? lut[(int) Math.round(cache.vectors().temperature(i) * 65535)]
          : 0;
    return cache.scalar().available(i) ? lut[cache.scalar().value(i)] : 0;
  }

  private void affect(int i) {
    if (i < 0) return;
    dirty.set(i);
    for (int f = 0; f < 6; f++) {
      int n = neighbor(i, f);
      if (n >= 0) dirty.set(n);
    }
  }

  private double distanceSquared(int i) {
    double dx = x(i) * (double) size - cx,
        dy = y(i) * (double) size - cy,
        dz = z(i) * (double) size - cz;
    return dx * dx + dy * dy + dz * dz;
  }

  private int displayColor(int i) {
    int color = base[i];
    if (color == 0) return 0;
    if (view.radius() == 0) return color;
    double d = Math.sqrt(distanceSquared(i)),
        margin = size * 2.,
        fade = Math.max(0, Math.min(1, (view.radius() + margin - d) / margin));
    if (fade >= 1) return color;
    fade = fade * fade * (3 - 2 * fade);
    int alpha = (int) Math.round((color >>> 24) * fade);
    return alpha == 0 ? 0 : alpha << 24 | color & 0xffffff;
  }

  public void update(OverlayView options, double cameraX, double cameraY, double cameraZ) {
    double X = Math.rint(cameraX / size) * size,
        Y = Math.rint(cameraY / size) * size,
        Z = Math.rint(cameraZ / size) * size;
    boolean moved = !options.equals(view) || X != cx || Y != cy || Z != cz;
    boolean changed = serial != cache.serial();
    if (!moved && !changed) return;
    updates++;
    view = options;
    cx = X;
    cy = Y;
    cz = Z;
    serial = cache.serial();
    var modifications = cache.consumeChanges();
    if (baseEmpty()) {
      if (blocks) for (int i : cache.blocks().indices()) modifications.set(i);
      else modifications.set(0, count);
    }
    for (int i = modifications.nextSetBit(0);
        i >= 0 && i < count;
        i = modifications.nextSetBit(i + 1)) {
      int color = sourceColor(i);
      boolean vectorChanged = arrows;
      if (color == base[i] && !vectorChanged) continue;
      base[i] = color;
      if (blocks && regionOf[i] < 0 && color != 0) assign(i);
      affect(i);
    }
    if (moved) {
      if (blocks) {
        for (var r : regions) for (int i : r.cells()) affect(i);
      } else dirty.set(0, count);
    }
    var changedRegions = new BitSet();
    var visualChanges = new BitSet();
    for (int i = dirty.nextSetBit(0); i >= 0; i = dirty.nextSetBit(i + 1)) {
      int color = displayColor(i);
      boolean oldActive = active.get(i), wasNear = near.get(i);
      boolean isNear = distanceSquared(i) <= 36;
      if (color != rgba[i]) visualChanges.set(i);
      rgba[i] = color;
      if (color != 0) active.set(i);
      else active.clear(i);
      near.set(i, isNear);
      if (color == 0 && oldActive || oldActive && wasNear != isNear)
        for (int f = 0; f < 6; f++) {
          int n = neighbor(i, f);
          if (n >= 0) dirty.set(n);
        }
    }
    // Neighbors are refreshed before masks, so an incremental edit cannot leave a stale internal
    // face.
    for (int i = dirty.nextSetBit(0); i >= 0; i = dirty.nextSetBit(i + 1)) {
      int mask = active.get(i) ? 63 : 0;
      if (mask != 0 && !arrows && (blocks || view.boundaries() && !near.get(i))) {
        for (int f = 0; f < 6; f++) {
          int n = neighbor(i, f);
          if (n >= 0 && active.get(n) && (blocks || !near.get(n) && rgba[n] == rgba[i]))
            mask &= ~(1 << f);
        }
      }
      int quality = arrows ? (!view.arrowLod() || distanceSquared(i) <= 24 * 24 ? 2 : 1) : 0;
      boolean vectorChanged = arrows && modifications.get(i) && active.get(i);
      if (regionOf[i] >= 0) {
        if (mask != faces[i] || visualChanges.get(i) || quality != arrowQuality[i] || vectorChanged)
          changedRegions.set(regionOf[i]);
        facesCount += Integer.bitCount(mask) - Integer.bitCount(faces[i]);
      }
      faces[i] = mask;
      arrowQuality[i] = quality;
    }
    for (int r = changedRegions.nextSetBit(0); r >= 0; r = changedRegions.nextSetBit(r + 1))
      regions.get(r).revision++;
    dirty.clear();
  }

  private boolean initialized;

  private boolean baseEmpty() {
    if (initialized) return false;
    initialized = true;
    return true;
  }

  public int arrowQuality(int i) {
    return arrowQuality[i];
  }

  public void cubes(Region region, OverlayCubes.Consumer out) {
    if (arrows) return;
    float side = blocks ? .98f : size * .98f;
    for (int i : region.cells())
      if (faces[i] != 0)
        out.cube(
            x(i) * size - side * .5f,
            y(i) * size - side * .5f,
            z(i) * size - side * .5f,
            side,
            rgba[i],
            faces[i]);
  }

  public void arrows(Region region, OverlayArrows.Consumer out) {
    if (!arrows) return;
    for (int i : region.cells())
      if (active.get(i)) OverlayArrows.cell(cache, i, rgba[i], arrowQuality(i), out);
  }
}
