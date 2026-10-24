package com.taremon.shores.ecology;

import com.google.gson.*;
import com.taremon.shores.genetics.ShellPhenotypes;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Collision support from solid native shell fragments, without rescaling the mesh. */
public final class ShellBodyBounds {
  private record Geometry(List<AABB> fragments, List<AABB> prefixes) {}

  private static final Map<String, Geometry> CACHE = new ConcurrentHashMap<>();
  private static final AABB EMPTY = new AABB(-1. / 32, 0, -1. / 32, 1. / 32, 1. / 16, 1. / 32);

  private static float[] vector(JsonObject v, String key) {
    var a = v.getAsJsonArray(key);
    return new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
  }

  private static Geometry load(String kind) {
    try (var in =
            ShellBodyBounds.class.getResourceAsStream(
                "/assets/taremon_shores/shell_growth/" + kind + ".json");
        var reader = new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)) {
      var fragments = new ArrayList<AABB>();
      var prefixes = new ArrayList<AABB>();
      AABB union = null;
      for (var raw : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("voxels")) {
        var v = raw.getAsJsonObject();
        var a = vector(v, "from");
        var b = vector(v, "to");
        AABB box = null;
        if (b[0] > a[0]
            && b[1] > a[1]
            && b[2] > a[2]
            && !(v.has("pearl") && v.get("pearl").getAsBoolean())) {
          var p = vector(v, "pivot");
          var rot = vector(v, "rotation");
          var m =
              new Matrix3f()
                  .rotateZ((float) Math.toRadians(rot[2]))
                  .rotateY((float) Math.toRadians(rot[1]))
                  .rotateX((float) Math.toRadians(rot[0]));
          for (int i = 0; i < 8; i++) {
            var q =
                m.transform(
                    new Vector3f(
                        ((i & 1) == 0 ? a[0] : b[0]) - p[0],
                        ((i & 2) == 0 ? a[1] : b[1]) - p[1],
                        ((i & 4) == 0 ? a[2] : b[2]) - p[2]));
            double x = (q.x + p[0]) / 16 - .5, y = (q.y + p[1]) / 16, z = (q.z + p[2]) / 16 - .5;
            var point = new AABB(x, y, z, x, y, z);
            box = box == null ? point : box.minmax(point);
          }
          union = union == null ? box : union.minmax(box);
        }
        fragments.add(box);
        prefixes.add(union == null ? EMPTY : union);
      }
      return new Geometry(Collections.unmodifiableList(fragments), List.copyOf(prefixes));
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read shell collision geometry " + kind, e);
    }
  }

  public static AABB local(String kind, String phenotype, int step, ShellVoxelState state) {
    var g =
        CACHE.computeIfAbsent(ShellPhenotypes.geometryKind(kind, phenotype), ShellBodyBounds::load);
    int n = Math.max(0, Math.min(step, g.fragments.size()));
    if (n == 0) return EMPTY;
    if (!state.damaged()) return g.prefixes.get(n - 1);
    AABB union = null;
    for (int i = 0; i < n; i++)
      if (state.present(i, n) && g.fragments.get(i) != null)
        union = union == null ? g.fragments.get(i) : union.minmax(g.fragments.get(i));
    return union == null ? EMPTY : union;
  }

  public static AABB world(AABB box, double x, double y, double z, float yaw) {
    double angle = Math.toRadians(180 - yaw), c = Math.cos(angle), s = Math.sin(angle);
    double cx = (box.minX + box.maxX) * .5,
        cz = (box.minZ + box.maxZ) * .5,
        hx = box.getXsize() * .5,
        hz = box.getZsize() * .5;
    double px = x + c * cx + s * cz,
        pz = z - s * cx + c * cz,
        rx = Math.abs(c) * hx + Math.abs(s) * hz,
        rz = Math.abs(s) * hx + Math.abs(c) * hz;
    return new AABB(px - rx, y + box.minY, pz - rz, px + rx, y + box.maxY, pz + rz);
  }

  /** Same juvenile growth transition for collision geometry and visual geometry. */
  public static String visualKind(String kind, boolean owned, boolean baby, int step) {
    int cap =
        switch (kind) {
          case "baby_clam_shell" -> 52;
          case "baby_mussel_shell" -> 42;
          case "baby_oyster_shell" -> 34;
          default -> Integer.MAX_VALUE;
        };
    return cap != Integer.MAX_VALUE && (owned && !baby || step > cap) ? "matured_" + kind : kind;
  }

  private ShellBodyBounds() {}
}
