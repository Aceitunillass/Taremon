package com.taremon.shores.network;

import com.google.gson.JsonObject;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.environment.CellKey3D;

public final class GridDiagnostics {
  private GridDiagnostics() {}

  public static void add(
      JsonObject data, EcosystemData.Anchor anchor, String world, double x, double y, double z) {
    if (anchor == null) {
      data.addProperty("gridStatus", "No affiliated Anchor");
      return;
    }
    var grid = anchor.grid(world);
    data.addProperty(
        "gridStatus",
        anchor.contains(x, y, z) ? "Inside complete-cell volume" : "Outside affiliated Anchor");
    data.addProperty("gridWidth", 3);
    if (!anchor.contains(x, y, z)) return;
    long k = grid.cellAt(x, y, z);
    var l = grid.layout();
    data.addProperty("gridCellX", CellKey3D.x(k));
    data.addProperty("gridCellY", CellKey3D.y(k));
    data.addProperty("gridCellZ", CellKey3D.z(k));
    data.addProperty("gridCellKey", Long.toString(k));
    data.addProperty(
        "gridCellBounds",
        "X ["
            + l.minX(k)
            + ", "
            + (l.minX(k) + 3)
            + "), Y ["
            + l.minY(k)
            + ", "
            + (l.minY(k) + 3)
            + "), Z ["
            + l.minZ(k)
            + ", "
            + (l.minZ(k) + 3)
            + ")");
  }
}
