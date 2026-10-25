package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.google.gson.*;
import java.io.*;
import java.util.*;

/** Immutable server geometry; no resource parsing while drilling or carrying. */
final class ReferenceShellGeometry100 {
  public record Voxel(int index, double x, double y, double z, boolean pearl) {}

  private static final Map<String, List<Voxel>> CACHE =
      new java.util.concurrent.ConcurrentHashMap<>();

  public static List<Voxel> voxels(String kind) {
    if (kind == null || kind.isBlank()) return List.of();
    return CACHE.computeIfAbsent(kind, ReferenceShellGeometry100::load);
  }

  private static List<Voxel> load(String kind) {
    String path = "/assets/taremon_shores/shell_growth/" + kind + ".json";
    try (var in = ReferenceShellGeometry100.class.getResourceAsStream(path)) {
      if (in == null) {
        com.mojang.logging.LogUtils.getLogger().error("Missing shell geometry resource: {}", path);
        return List.of();
      }
      return parse(new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
    } catch (IOException | RuntimeException e) {
      com.mojang.logging.LogUtils.getLogger().error("Cannot load shell geometry resource: " + path, e);
      return List.of();
    }
  }

  /** Validate the document shape before accessing coordinates; report malformed resources explicitly. */
  static List<Voxel> parse(Reader reader) {
    var document = JsonParser.parseReader(reader);
    if (!document.isJsonObject()) throw new IllegalArgumentException("Expected shell geometry object");
    var root = document.getAsJsonObject();
    var voxels = root.get("voxels");
    if (voxels == null || !voxels.isJsonArray())
      throw new IllegalArgumentException("Expected shell voxels array");
    var out = new ArrayList<Voxel>();
    int index = 0;
    for (var value : voxels.getAsJsonArray()) {
      var v = value.getAsJsonObject();
      var a = vector(v, "from");
      var b = vector(v, "to");
      var pivot = vector(v, "pivot");
      var rotation = vector(v, "rotation");
      double[] c = new double[3];
      for (int i = 0; i < 3; i++)
        c[i] =
            (a.get(i).getAsDouble() + b.get(i).getAsDouble()) * .5 - pivot.get(i).getAsDouble();
      for (int axis = 0; axis < 3; axis++) {
        int first = (axis + 1) % 3, second = (axis + 2) % 3;
        double angle = Math.toRadians(rotation.get(axis).getAsDouble()),
            x = c[first],
            y = c[second];
        c[first] = x * Math.cos(angle) - y * Math.sin(angle);
        c[second] = x * Math.sin(angle) + y * Math.cos(angle);
      }
      for (int i = 0; i < 3; i++) c[i] = (c[i] + pivot.get(i).getAsDouble()) / 16.;
      out.add(
          new Voxel(
              index++,
              c[0] - .5,
              c[1],
              c[2] - .5,
              v.has("pearl") && v.get("pearl").getAsBoolean()));
    }
    return List.copyOf(out);
  }

  /** Reject malformed/non-finite resources before they enter burial, collision or render transforms. */
  private static JsonArray vector(JsonObject voxel, String name) {
    var values = voxel.getAsJsonArray(name);
    if (values == null || values.size() != 3)
      throw new IllegalArgumentException("Expected three shell coordinates: " + name);
    for (var value : values)
      if (!Double.isFinite(value.getAsDouble()))
        throw new IllegalArgumentException("Non-finite shell coordinate: " + name);
    return values;
  }

  /** A narrow radial bore from the selected real surface voxel into the cavity. */
  public static List<Integer> bore(String kind, int selected) {
    var geometry = voxels(kind);
    if (selected < 0 || selected >= geometry.size()) return List.of();
    var point = geometry.get(selected);
    double dx = -point.x,
        dy = .35 - point.y,
        dz = -point.z,
        length = Math.sqrt(dx * dx + dy * dy + dz * dz);
    if (length < 1e-9) return List.of(selected);
    dx /= length;
    dy /= length;
    dz /= length;
    final double X = dx, Y = dy, Z = dz;
    var hit = new ArrayList<Voxel>();
    for (var v : geometry) {
      if (v.pearl) continue;
      double x = v.x - point.x, y = v.y - point.y, z = v.z - point.z, t = x * X + y * Y + z * Z;
      if (t < -.04 || t > length + .04) continue;
      double perpendicular = x * x + y * y + z * z - t * t;
      if (perpendicular < .0045) hit.add(v);
    }
    hit.sort(
        Comparator.comparingDouble(
            v -> (v.x - point.x) * X + (v.y - point.y) * Y + (v.z - point.z) * Z));
    return hit.stream().map(Voxel::index).toList();
  }
}
