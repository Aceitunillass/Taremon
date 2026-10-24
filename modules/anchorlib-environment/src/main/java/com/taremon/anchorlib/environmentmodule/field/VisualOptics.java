package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.*;
import java.util.Arrays;
import java.util.function.LongFunction;

/** Immutable after preparation. One water-body surface/exposure pair per cell; no extra world scans in rendering. */
public final class VisualOptics {
  private final AnchorGeometry geometry;
  private final float[] values;
  private int column;

  public VisualOptics(AnchorGeometry geometry) {
    this.geometry = geometry;
    values = new float[geometry.cellCount() * 2];
    Arrays.fill(values, Float.NaN);
  }

  public boolean prepare(LongFunction<WaterBodyProfile> sample) {
    int columns = geometry.horizontalCount();
    while (column < columns) {
      long horizontal = geometry.keyAtIndex(column);
      var probe = sample.apply(horizontal);
      if (probe == null) return false;
      for (int layer = 0; layer < geometry.axisCells(); layer++) {
        int i = column + layer * columns;
        var p = sample.apply(geometry.keyAtIndex(i));
        if (p == null) return false;
        values[i * 2] = (float) p.surfaceY();
        values[i * 2 + 1] = (float) p.exposure();
      }
      column++;
    }
    return true;
  }

  public double progress() {
    return column / (double) geometry.horizontalCount();
  }

  public boolean ready() {
    return column == geometry.horizontalCount();
  }

  public float[] values() {
    if (!ready()) throw new IllegalStateException("Optics not ready");
    return values.clone();
  }
}
