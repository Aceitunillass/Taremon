package com.taremon.shores.biology;

import com.taremon.shores.ecology.ShoreMorph;
import com.google.gson.*;
import net.minecraft.world.phys.*;

/** Native rig body/head/claw envelope, rotated with the animal, excluding fine feelers.
 * A long shrimp is not a sphere whose diameter equals its entire body length. */
public final class ShrimpBodyBounds {
  private static final java.util.Map<String, double[]> SHAPES = read();

  private static java.util.Map<String, double[]> read() {
    try (var r =
        new java.io.InputStreamReader(
            java.util.Objects.requireNonNull(
                ShrimpBodyBounds.class.getResourceAsStream(
                    "/assets/taremon_shores/biology/shrimp_body_bounds.json")))) {
      var out = new java.util.HashMap<String, double[]>();
      JsonParser.parseReader(r)
          .getAsJsonObject()
          .entrySet()
          .forEach(
              e -> {
                var a = e.getValue().getAsJsonArray();
                var v = new double[6];
                for (int i = 0; i < 6; i++) v[i] = a.get(i).getAsDouble();
                out.put(e.getKey(), v);
              });
      return java.util.Map.copyOf(out);
    } catch (Exception e) {
      throw new IllegalStateException("Missing native shrimp body descriptors", e);
    }
  }

  public static AABB at(ShoreMorph morph, boolean baby, Vec3 origin, float yaw) {
    var b = SHAPES.get((baby ? "baby/" : "") + morph.model);
    if (b == null) throw new IllegalArgumentException(morph.name());
    double angle = Math.toRadians(180 - yaw),
        c = Math.cos(angle),
        s = Math.sin(angle),
        minX = 1e9,
        minZ = 1e9,
        maxX = -1e9,
        maxZ = -1e9;
    for (int i = 0; i < 4; i++) {
      double x = b[(i & 1) == 0 ? 0 : 3],
          z = b[(i & 2) == 0 ? 2 : 5],
          X = x * c + z * s,
          Z = z * c - x * s;
      minX = Math.min(minX, X);
      maxX = Math.max(maxX, X);
      minZ = Math.min(minZ, Z);
      maxZ = Math.max(maxZ, Z);
    }
    return new AABB(
        origin.x + minX,
        origin.y,
        origin.z + minZ,
        origin.x + maxX,
        origin.y + b[4],
        origin.z + maxZ);
  }

  private ShrimpBodyBounds() {}
}
