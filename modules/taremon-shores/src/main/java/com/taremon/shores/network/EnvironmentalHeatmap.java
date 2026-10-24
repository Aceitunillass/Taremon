package com.taremon.shores.network;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.ecology.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environment.ScalarValue;
import net.minecraft.server.level.ServerLevel;

/** Full 3D deterministic indexed geometry. Never a player-Y slice or a parallel simulator. */
public final class EnvironmentalHeatmap {
  private EnvironmentalHeatmap() {}

  public static boolean metric(String id) {
    return com.taremon.shores.overlay.ShoreOverlays.REGISTRY.metric(id)
        instanceof com.taremon.anchorlib.overlay.ScalarMetric<?>;
  }

  public static int warm(ServerLevel level, EcosystemData.Anchor a, int cursor, String metric) {
    var env = a.environment(level);
    env.debugBudget();
    for (int n = 0; n < PhysicalModel.DEBUG_SCANS; n++) {
      long key = a.geometry.keyAtIndex(cursor);
      env.cell(key);
      if (metric.equals("depth")) env.depth(key, true);
      if (metric.equals("light")) env.light(key, true);
      cursor = (cursor + 1) % a.geometry.cellCount();
    }
    return cursor;
  }

  public static QuantizedVolume capture(ServerLevel level, EcosystemData.Anchor a, String metric) {
    if (!metric(metric)) throw new IllegalArgumentException();
    var definition =
        (com.taremon.anchorlib.overlay.ScalarMetric<
                com.taremon.shores.overlay.ShoreOverlays.Context>)
            com.taremon.shores.overlay.ShoreOverlays.REGISTRY.metric(metric);
    var context = new com.taremon.shores.overlay.ShoreOverlays.Context(level, a);
    var out = new QuantizedVolume(a.geometry.cellCount());
    for (int i = 0; i < out.count(); i++) {
      var v = definition.provider().sample(context, a.geometry.keyAtIndex(i));
      out.set(i, v.available(), v.available() ? definition.normalized(v.value()) : 0);
    }
    return out;
  }
}
