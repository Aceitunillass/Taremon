package com.taremon.shores.client;

import java.util.*;
import software.bernie.geckolib.cache.object.GeoBone;

/** One final visible pose per module; reuse snapshots without allocating a pose for every frame. */
final class FrozenGeoPose {
  private static final class Part {
    float x, y, z, px, py, pz, sx, sy, sz;
    boolean hidden, children;

    void capture(GeoBone b) {
      x = b.getRotX();
      y = b.getRotY();
      z = b.getRotZ();
      px = b.getPosX();
      py = b.getPosY();
      pz = b.getPosZ();
      sx = b.getScaleX();
      sy = b.getScaleY();
      sz = b.getScaleZ();
      hidden = b.isHidden();
      children = b.isHidingChildren();
    }

    void apply(GeoBone b) {
      b.updateRotation(x, y, z);
      b.updatePosition(px, py, pz);
      b.updateScale(sx, sy, sz);
      b.setHidden(hidden);
      b.setChildrenHidden(children);
    }
  }

  private final Map<String, Part> parts = new HashMap<>();

  void capture(Collection<GeoBone> bones) {
    for (var b : bones) parts.computeIfAbsent(b.getName(), key -> new Part()).capture(b);
  }

  boolean restore(Collection<GeoBone> bones) {
    if (parts.isEmpty()) return false;
    for (var b : bones) {
      var p = parts.get(b.getName());
      if (p != null) p.apply(b);
    }
    return true;
  }
}
