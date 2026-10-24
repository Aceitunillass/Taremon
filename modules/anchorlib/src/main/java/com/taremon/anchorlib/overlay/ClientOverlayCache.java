package com.taremon.anchorlib.overlay;

import java.util.*;

/** CPU-side selection, full/delta cache and mesh revision, testable without OpenGL. */
public final class ClientOverlayCache {
  private final BitSet changedCells = new BitSet();

  public BitSet consumeChanges() {
    var out = (BitSet) changedCells.clone();
    changedCells.clear();
    return out;
  }

  private final OverlayRegistry<?> registry;
  private OverlaySelection selection;
  private UUID anchor;
  private String dimension;
  private OverlayNetwork.Snapshot header;
  private OverlayGeometry geometry;
  private ScalarBuffer scalar;
  private VectorBuffer vectors;
  private BlockBuffer blocks;
  private long serial;

  public ClientOverlayCache(OverlayRegistry<?> registry) {
    this.registry = registry;
    selection = OverlaySelection.off(registry.id());
  }

  public OverlayRegistry<?> registry() {
    return registry;
  }

  public OverlaySelection selection() {
    return selection;
  }

  public long serial() {
    return serial;
  }

  public OverlayNetwork.Snapshot header() {
    return header;
  }

  public OverlayGeometry geometry() {
    return geometry;
  }

  public ScalarBuffer scalar() {
    return scalar;
  }

  public VectorBuffer vectors() {
    return vectors;
  }

  public BlockBuffer blocks() {
    return blocks;
  }

  public boolean select(OverlaySelection next) {
    if (!registry.id().equals(next.registry()) || !registry.accepts(next.metric(), next.filter()))
      return false;
    boolean changed = !selection.equals(next);
    if (!selection.metric().equals(next.metric())) clearSnapshot();
    else if (changed) {
      serial++;
      if (geometry != null)
        changedCells.set(0, blocks == null ? geometry.count() : geometry.box().count());
    }
    selection = next;
    return changed;
  }

  public void context(UUID anchor, String dimension) {
    if (!Objects.equals(this.anchor, anchor) || !Objects.equals(this.dimension, dimension))
      clearSnapshot();
    this.anchor = anchor;
    this.dimension = dimension;
  }

  public void clearSnapshot() {
    changedCells.clear();
    header = null;
    geometry = null;
    scalar = null;
    vectors = null;
    blocks = null;
    serial++;
  }

  public void reset() {
    selection = OverlaySelection.off(registry.id());
    anchor = null;
    dimension = null;
    clearSnapshot();
  }

  public int loadedPercent() {
    if (header == null) return 0;
    int count =
        header.family() != OverlayMetric.Family.BLOCK_CATEGORICAL
            ? geometry.count()
            : geometry.box().count();
    return (int) Math.round(100.0 * header.loaded() / count);
  }

  public boolean receive(OverlayNetwork.Snapshot packet) {
    var metric = registry.metric(selection.metric());
    if (!selection.active()
        || !registry.id().equals(packet.registry())
        || !selection.metric().equals(packet.metric())
        || metric == null
        || metric.family() != packet.family()
        || anchor == null
        || !anchor.equals(packet.anchor())
        || !Objects.equals(dimension, packet.dimension())) return false;
    boolean same =
        header != null
            && header.anchor().equals(packet.anchor())
            && header.metric().equals(packet.metric())
            && header.x() == packet.x()
            && header.y() == packet.y()
            && header.z() == packet.z();
    if (!packet.full() && (!same || packet.revision() < header.revision())) return false;
    try {
      var shape = packet.full() ? packet.geometry() : geometry;
      boolean topology = !same || !shape.equals(geometry);
      boolean changed = topology;
      byte[] data = packet.bytes();
      BitSet touched = new BitSet();
      if (topology || packet.full())
        touched.set(
            0,
            packet.family() == OverlayMetric.Family.BLOCK_CATEGORICAL
                ? shape.box().count()
                : shape.count());
      else {
        int stride =
            packet.family() == OverlayMetric.Family.CELL_VECTOR
                ? 11
                : packet.family() == OverlayMetric.Family.BLOCK_CATEGORICAL
                    ? 4
                    : 3 + ((ScalarMetric<?>) metric).precision() / 8;
        if (data.length % stride != 0) throw new IllegalArgumentException();
        for (int p = 0; p < data.length; p += stride) {
          int i =
              packet.family() == OverlayMetric.Family.BLOCK_CATEGORICAL
                  ? (data[p] & 255) << 16 | (data[p + 1] & 255) << 8 | data[p + 2] & 255
                  : (data[p] & 255) << 8 | data[p + 1] & 255;
          touched.set(i);
        }
      }
      BitSet actual = new BitSet();
      if (packet.family() == OverlayMetric.Family.CELL_SCALAR) {
        var next =
            packet.full()
                ? ScalarBuffer.full(shape.count(), data, ((ScalarMetric<?>) metric).precision())
                : data.length == 0 ? scalar : ScalarBuffer.apply(scalar, data);
        if (topology) actual.or(touched);
        else
          for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1))
            if (!next.sameCell(i, scalar)) actual.set(i);
        changed |= !actual.isEmpty();
        scalar = next;
        blocks = null;
        vectors = null;
      } else if (packet.family() == OverlayMetric.Family.CELL_VECTOR) {
        var next =
            packet.full()
                ? VectorBuffer.full(shape.count(), data)
                : data.length == 0 ? vectors : VectorBuffer.apply(vectors, data);
        if (topology) actual.or(touched);
        else
          for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1))
            if (!next.sameCell(i, vectors)) actual.set(i);
        changed |= !actual.isEmpty();
        vectors = next;
        scalar = null;
        blocks = null;
      } else {
        var next =
            packet.full()
                ? BlockBuffer.full(shape.box().count(), data)
                : data.length == 0 ? blocks : BlockBuffer.apply(blocks, data);
        var c = (CategoricalMetric<?>) metric;
        for (int i : next.indices())
          if ((next.mask(i) & ~c.allowedMask()) != 0) throw new IllegalArgumentException();
        if (topology) actual.or(touched);
        else
          for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1))
            if (next.mask(i) != blocks.mask(i)) actual.set(i);
        changed |= !actual.isEmpty();
        blocks = next;
        scalar = null;
        vectors = null;
      }
      if (packet.full() && same)
        changed |=
            !shape.box().equals(geometry.box())
                || shape.cellSize() != geometry.cellSize()
                || !Arrays.equals(shape.keys(), geometry.keys());
      geometry = shape;
      header = packet;
      changedCells.or(actual);
      if (changed) serial++;
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  public int categoricalColor(int mask) {
    var m = registry.metric(selection.metric());
    if (!(m instanceof CategoricalMetric<?> c)) return 0;
    var category = c.category(selection.filter());
    return category != null && category.matches(mask) ? c.alpha() << 24 | category.rgb() : 0;
  }
}
