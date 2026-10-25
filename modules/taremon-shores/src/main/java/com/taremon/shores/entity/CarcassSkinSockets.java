package com.taremon.shores.entity;

import com.google.gson.*;
import com.taremon.shores.biology.ColonialHost;
import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Parse completely before publishing; invalid synchronized presentation data cannot replace valid sockets. */
final class CarcassSkinSockets {
  static List<ColonialHost.Socket> parse(String json) {
    var root = JsonParser.parseString(json);
    if (!root.isJsonArray()) throw new IllegalArgumentException("Expected carcass socket array");
    var out = new ArrayList<ColonialHost.Socket>();
    for (int i = 0; i < root.getAsJsonArray().size(); i++) {
      var raw = root.getAsJsonArray().get(i);
      if (!raw.isJsonArray() || raw.getAsJsonArray().size() != 8)
        throw new IllegalArgumentException("Expected eight carcass socket fields at [" + i + "]");
      var row = raw.getAsJsonArray();
      if (!row.get(0).isJsonPrimitive() || !row.get(0).getAsJsonPrimitive().isString())
        throw new IllegalArgumentException("Expected carcass socket identifier at [" + i + "][0]");
      double[] values = new double[7];
      for (int j = 0; j < 7; j++) {
        if (!row.get(j + 1).isJsonPrimitive())
          throw new IllegalArgumentException("Invalid carcass socket coordinate at [" + i + "][" + (j + 1) + "]");
        values[j] = row.get(j + 1).getAsDouble();
        if (!Double.isFinite(values[j]))
          throw new IllegalArgumentException("Non-finite carcass socket coordinate at [" + i + "][" + (j + 1) + "]");
      }
      out.add(new ColonialHost.Socket(row.get(0).getAsString(),
          new Vec3(values[0], values[1], values[2]), new Vec3(values[3], values[4], values[5]), values[6]));
    }
    return List.copyOf(out);
  }

  private CarcassSkinSockets() {}
}
