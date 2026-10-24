package com.taremon.shores.network;

import com.google.gson.*;
import com.taremon.anchorlib.environment.ScalarValue;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

public final class EnvironmentalDiagnostics {
  private EnvironmentalDiagnostics() {}

  private static void scalar(JsonObject o, String id, ScalarValue v) {
    o.add(id, v.available() ? new JsonPrimitive(v.value()) : JsonNull.INSTANCE);
  }

  public static JsonObject values(
      ServerLevel level, EcosystemData.Anchor anchor, double x, double y, double z) {
    JsonObject o = new JsonObject();
    MarineEnvironment.Cell cell = null;
    MarineEnvironment env = null;
    if (anchor != null && anchor.contains(x, y, z)) {
      env = anchor.environment(level);
      cell = env.cell(env.grid().cellAt(x, y, z));
    }
    ScalarValue moisture = cell == null ? ScalarValue.UNAVAILABLE : cell.moisture();
    scalar(o, "moisture", moisture);
    scalar(o, "temperature", cell == null ? ScalarValue.UNAVAILABLE : cell.temperature());
    scalar(
        o,
        "depth",
        cell == null ? ScalarValue.UNAVAILABLE : env.depth(env.grid().cellAt(x, y, z), false));
    scalar(
        o,
        "light",
        cell == null ? ScalarValue.UNAVAILABLE : env.light(env.grid().cellAt(x, y, z), false));
    scalar(
        o,
        "marofygna",
        anchor == null
            ? ScalarValue.UNAVAILABLE
            : ScalarValue.available(
                moisture.available()
                        && moisture.value() >= PhysicalModel.FILTER_THRESHOLD
                        && anchor.contains(x, y, z)
                    ? com.taremon.shores.biology.CellResources.normalize(
                        anchor.biology.localFood(
                            anchor.grid(level.dimension().location().toString()).cellAt(x, y, z)))
                    : 0));
    scalar(o, "maropynma", ScalarValue.UNAVAILABLE);
    scalar(o, "parosynfa", ScalarValue.UNAVAILABLE);
    o.addProperty(
        "cellCenterY", cell == null ? y : env.grid().layout().centerY(env.grid().cellAt(x, y, z)));
    com.taremon.shores.biology.BiologyInspection.values(o, level, anchor, x, y, z);
    o.addProperty(
        "substrate",
        SubstrateTraits.describe(
            PhysicalAffordances.traits(level, BlockPos.containing(x, y, z).below())));
    return o;
  }
}
