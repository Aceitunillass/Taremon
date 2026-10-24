package com.taremon.anchorlib.overlay;

import com.taremon.anchorlib.environment.CellKey3D;

/** CPU mesh input shared by both families, without world reads. */
public final class OverlayCubes {
  private OverlayCubes() {}

  @FunctionalInterface
  public interface Consumer {
    void cube(float x, float y, float z, float side, int rgba, int faces);
  }

  public static void visit(ClientOverlayCache cache, Consumer sink) {
    if (cache.header() == null || cache.vectors() != null) return;
    var shape = cache.geometry();
    if (cache.scalar() != null) {
      var metric = (ScalarMetric<?>) cache.registry().metric(cache.selection().metric());
      float side = shape.cellSize() * .98f;
      for (int i = 0; i < shape.count(); i++) {
        if (!cache.scalar().available(i)) continue;
        long key = shape.key(i);
        sink.cube(
            CellKey3D.x(key) * shape.cellSize() - side / 2,
            CellKey3D.y(key) * shape.cellSize() - side / 2,
            CellKey3D.z(key) * shape.cellSize() - side / 2,
            side,
            metric.quantizedRgba(cache.scalar().value(i)),
            63);
      }
    } else {
      var box = shape.box();
      for (int i : cache.blocks().indices()) {
        int color = cache.categoricalColor(cache.blocks().mask(i));
        if (color == 0) continue;
        int x = box.x(i), y = box.y(i), z = box.z(i), faces = 63;
        // Adjacent matching blocks need no buried internal faces; keep the visual inset on exposed
        // faces.
        for (int f = 0; f < 6; f++) {
          int n =
              box.index(
                  x + (f == 0 ? -1 : f == 1 ? 1 : 0),
                  y + (f == 2 ? -1 : f == 3 ? 1 : 0),
                  z + (f == 4 ? -1 : f == 5 ? 1 : 0));
          if (n >= 0 && cache.categoricalColor(cache.blocks().mask(n)) != 0) faces &= ~(1 << f);
        }
        if (faces != 0) sink.cube(x - .49f, y - .49f, z - .49f, .98f, color, faces);
      }
    }
  }
}
