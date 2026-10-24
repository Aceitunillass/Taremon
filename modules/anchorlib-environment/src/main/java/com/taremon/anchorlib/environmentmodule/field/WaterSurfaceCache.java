package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.*;
import it.unimi.dsi.fastutil.longs.*;

/** Horizontal derived helper only; no moisture/temperature or cell lifecycle. */
public final class WaterSurfaceCache {
  private static final class Surface {
    boolean dirty = true;
    double value = Double.NaN;
    DominantWaterBody body;
  }

  private final CellSampler sampler;
  private final Long2ObjectOpenHashMap<Surface> entries = new Long2ObjectOpenHashMap<>();
  private long revision;

  public long revision() {
    return revision;
  }

  private long tick = Long.MIN_VALUE;
  private int scans;

  public WaterSurfaceCache(CellSampler sampler) {
    this.sampler = sampler;
  }

  public WaterBodyProfile profile(long cell, boolean debug) {
    long k = CellKey3D.pack(CellKey3D.x(cell), 0, CellKey3D.z(cell));
    if (!sampler.loaded(k)) return WaterBodyProfile.UNKNOWN;
    Surface s = entries.get(k);
    if (s == null) {
      s = new Surface();
      entries.put(k, s);
    }
    if (tick != sampler.worldTick()) {
      tick = sampler.worldTick();
      scans = 0;
    }
    if (s.dirty && scans < (debug ? 8 : 2)) {
      s.body = sampler.waterBody(k);
      s.value = s.body == null ? sampler.surface(k) : Double.NaN;
      s.dirty = false;
      scans++;
      revision++;
    }
    if (s.dirty) return WaterBodyProfile.UNKNOWN;
    return s.body == null ? new WaterBodyProfile(s.value, 1, 1, 0) : s.body.at(sampler.minY(cell));
  }

  public boolean ready(long cell) {
    if (!sampler.loaded(cell)) return true;
    var s = entries.get(CellKey3D.pack(CellKey3D.x(cell), 0, CellKey3D.z(cell)));
    return s != null && !s.dirty;
  }

  public boolean prepare() {
    boolean ready = true;
    for (var e : entries.long2ObjectEntrySet())
      if (e.getValue().dirty && sampler.loaded(e.getLongKey())) {
        profile(e.getLongKey(), false);
        if (e.getValue().dirty) ready = false;
      }
    return ready;
  }

  public double cached(long cell) {
    var s = entries.get(CellKey3D.pack(CellKey3D.x(cell), 0, CellKey3D.z(cell)));
    return s == null || s.dirty
        ? Double.NaN
        : s.body == null ? s.value : s.body.at(sampler.minY(cell)).surfaceY();
  }

  public double get(long cell, boolean debug) {
    return profile(cell, debug).surfaceY();
  }

  public void invalidate(long cell) {
    revision++;
    var s = entries.get(CellKey3D.pack(CellKey3D.x(cell), 0, CellKey3D.z(cell)));
    if (s != null) {
      s.dirty = true;
      s.value = Double.NaN;
    }
  }

  public void clear() {
    entries.clear();
    revision++;
  }
}
