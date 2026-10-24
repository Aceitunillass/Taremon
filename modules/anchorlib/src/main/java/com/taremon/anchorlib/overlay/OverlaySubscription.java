package com.taremon.anchorlib.overlay;

import java.util.*;
import java.util.function.*;

/** Server presentation session. Domain readiness/knowledge and authorization belong to the consumer. */
public final class OverlaySubscription<C> {
  private final OverlayRegistry<C> registry;
  private OverlaySelection selection;
  private ScalarBuffer scalar;
  private VectorBuffer vectors;
  private VectorMetric.Clock lastClock;
  private BlockBuffer blocks;
  private OverlayGeometry lastGeometry;

  private void geometry(OverlayGeometry g) {
    if (!g.equals(lastGeometry)) {
      scalar = null;
      vectors = null;
      blocks = null;
      lastClock = null;
      revision = -1;
      lastLoaded = -1;
      cursor = 0;
      paused = false;
      lastGeometry = g;
    }
  }

  private int cursor, lastLoaded = -1;
  private long revision = -1;
  private boolean paused;

  public OverlaySubscription(OverlayRegistry<C> registry) {
    this.registry = registry;
    selection = OverlaySelection.off(registry.id());
  }

  public OverlaySelection selection() {
    return selection;
  }

  public boolean select(OverlaySelection next) {
    if (!registry.id().equals(next.registry()) || !registry.accepts(next.metric(), next.filter()))
      return false;
    if (!selection.metric().equals(next.metric())) {
      scalar = null;
      vectors = null;
      lastClock = null;
      blocks = null;
      revision = -1;
      lastLoaded = -1;
      paused = false;
      cursor = 0;
    }
    selection = next;
    return true;
  }

  public void warm(
      C context, OverlayGeometry geometry, boolean ready, long worldTick, IntPredicate contains) {
    geometry(geometry);
    if (!selection.active()) return;
    if (!ready) {
      paused = true;
      return;
    }
    var metric = registry.metric(selection.metric());
    if (metric instanceof ScalarMetric<C> s) cursor = s.warmer().warm(context, cursor);
    else if (metric instanceof VectorMetric<C> v) cursor = v.warmer().warm(context, cursor);
    else if (metric instanceof CategoricalMetric<C> c)
      registry.blockCache(context, c, geometry.box(), contains).warm(worldTick, 2048);
  }

  public OverlayNetwork.Snapshot snapshot(
      C context,
      OverlayGeometry geometry,
      boolean ready,
      IntPredicate contains,
      LongPredicate known,
      UUID anchor,
      String dimension,
      int x,
      int y,
      int z) {
    geometry(geometry);
    if (!selection.active()) return null;
    if (!ready) {
      paused = true;
      return null;
    }
    var metric = registry.metric(selection.metric());
    byte[] data;
    boolean full;
    long nextRevision;
    int loaded;
    double time = 0, speed = 0;
    if (metric instanceof ScalarMetric<C> s) {
      if (paused && scalar != null)
        for (int i = 0; i < scalar.count(); i++)
          if (scalar.available(i) && !known.test(geometry.key(i))) return null;
      var next = new ScalarBuffer(geometry.count(), s.precision());
      for (int i = 0; i < geometry.count(); i++) {
        var v = s.provider().sample(context, geometry.key(i));
        next.set(i, v.available(), v.available() ? s.normalized(v.value()) : 0);
      }
      loaded = s.loaded().applyAsInt(context);
      full = scalar == null;
      data = full ? next.full() : next.delta(scalar);
      nextRevision = revision + 1;
      if (data == null && loaded == lastLoaded) {
        paused = false;
        return null;
      }
      if (data == null) data = new byte[0];
      if (!full && data.length >= next.fullBytes()) {
        full = true;
        data = next.full();
      }
      scalar = next;
    } else if (metric instanceof VectorMetric<C> v) {
      if (paused && vectors != null)
        for (int i = 0; i < vectors.count(); i++)
          if (vectors.available(i) && !known.test(geometry.key(i))) return null;
      var next = new VectorBuffer(geometry.count());
      for (int i = 0; i < geometry.count(); i++)
        next.set(i, v.provider().sample(context, geometry.key(i)));
      var clock = v.clock().sample(context);
      time = clock.time();
      speed = clock.speed();
      loaded = v.loaded().applyAsInt(context);
      full = vectors == null;
      data = full ? next.full() : next.delta(vectors);
      nextRevision = revision + 1;
      if (data == null && loaded == lastLoaded && clock.equals(lastClock)) {
        paused = false;
        return null;
      }
      if (data == null) data = new byte[0];
      if (!full && data.length >= next.fullBytes()) {
        full = true;
        data = next.full();
      }
      vectors = next;
      lastClock = clock;
    } else if (metric instanceof CategoricalMetric<C> c) {
      var cache = registry.blockCache(context, c, geometry.box(), contains);
      if (paused && blocks != null && !cache.complete()) return null;
      loaded =
          cache.complete()
              ? geometry.box().count()
              : Math.min(geometry.box().count() - 1, cache.processed());
      nextRevision = cache.revision();
      if (blocks != null && revision == nextRevision && loaded == lastLoaded) {
        paused = false;
        return null;
      }
      var next = cache.snapshot();
      full = blocks == null;
      data = full ? next.full() : next.delta(blocks);
      if (data == null) data = new byte[0];
      if (!full && data.length > next.size() * 4) {
        full = true;
        data = next.full();
      }
      blocks = next;
    } else return null;
    paused = false;
    lastLoaded = loaded;
    revision = nextRevision;
    return new OverlayNetwork.Snapshot(
        registry.id(),
        anchor,
        dimension,
        x,
        y,
        z,
        selection.metric(),
        metric.family(),
        revision,
        loaded,
        full,
        full ? geometry : null,
        data,
        time,
        speed);
  }
}
