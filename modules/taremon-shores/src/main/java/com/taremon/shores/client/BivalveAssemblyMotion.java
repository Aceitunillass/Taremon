package com.taremon.shores.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.entity.ArticulatedBody;
import java.io.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** One rigid pose for a completed shell and its enclosed anatomy; no voxel scaling. */
public final class BivalveAssemblyMotion {
  public record Rotation(float x, float y, float z) {}

  private record Clip(double length, boolean loop, double[] times, float[][] angles) {}

  private static Map<String, Clip> clips;
  private static ResourceManager resources;

  private record Point(float x, float y, float z) {}

  private record Support(List<Point> xy, List<Point> yz, List<Point> all, float floor) {}

  private static final Map<String, Support> supports = new HashMap<>();

  private static Reader reader(String path) throws IOException {
    return resources == null
        ? new InputStreamReader(
            Objects.requireNonNull(
                BivalveAssemblyMotion.class.getResourceAsStream("/assets/taremon_shores/" + path)),
            java.nio.charset.StandardCharsets.UTF_8)
        : resources.openAsReader(ResourceLocation.fromNamespaceAndPath("taremon_shores", path));
  }

  private static Support support(String kind) {
    return supports.computeIfAbsent(
        kind,
        k -> {
          try (var reader = reader("shell_growth/" + k + ".json")) {
            var data = JsonParser.parseReader(reader).getAsJsonObject();
            var points = new HashSet<Point>();
            float floor = Float.POSITIVE_INFINITY;
            for (var raw : data.getAsJsonArray("voxels")) {
              var v = raw.getAsJsonObject();
              var a = vector(v.getAsJsonArray("from"));
              var b = vector(v.getAsJsonArray("to"));
              var pivot = vector(v.getAsJsonArray("pivot"));
              var angles = vector(v.getAsJsonArray("rotation"));
              var m =
                  new Matrix3f()
                      .rotateZ((float) Math.toRadians(angles[2]))
                      .rotateY((float) Math.toRadians(angles[1]))
                      .rotateX((float) Math.toRadians(angles[0]));
              for (int i = 0; i < 8; i++) {
                var q =
                    m.transform(
                        new Vector3f(
                            ((i & 1) == 0 ? a[0] : b[0]) - pivot[0],
                            ((i & 2) == 0 ? a[1] : b[1]) - pivot[1],
                            ((i & 4) == 0 ? a[2] : b[2]) - pivot[2]));
                var point =
                    new Point(
                        (q.x + pivot[0]) / 16 - .5f,
                        (q.y + pivot[1]) / 16,
                        (q.z + pivot[2]) / 16 - .5f);
                points.add(point);
                floor = Math.min(floor, point.y);
              }
            }
            var all = List.copyOf(points);
            return new Support(hull(all, false), hull(all, true), all, floor);
          } catch (IOException ex) {
            throw new IllegalStateException("Missing bivalve support " + k, ex);
          }
        });
  }

  private static float u(Point p, boolean yz) {
    return yz ? p.z : p.x;
  }

  private static double cross(Point a, Point b, Point c, boolean yz) {
    return (u(b, yz) - u(a, yz)) * (c.y - a.y) - (b.y - a.y) * (u(c, yz) - u(a, yz));
  }

  private static List<Point> hull(List<Point> input, boolean yz) {
    var sorted =
        new TreeSet<Point>(
            Comparator.comparingDouble((Point p) -> u(p, yz)).thenComparingDouble(Point::y));
    sorted.addAll(input);
    var points = new ArrayList<>(sorted);
    if (points.size() < 3) return List.copyOf(points);
    var out = new ArrayList<Point>();
    for (var p : points) {
      while (out.size() > 1 && cross(out.get(out.size() - 2), out.getLast(), p, yz) <= 0)
        out.removeLast();
      out.add(p);
    }
    int lower = out.size();
    for (int i = points.size() - 2; i >= 0; i--) {
      var p = points.get(i);
      while (out.size() > lower && cross(out.get(out.size() - 2), out.getLast(), p, yz) <= 0)
        out.removeLast();
      out.add(p);
    }
    out.removeLast();
    return List.copyOf(out);
  }

  private static final Rotation ZERO = new Rotation(0, 0, 0);

  private static Map<String, Clip> parse(Reader reader) {
    var result = new HashMap<String, Clip>();
    var data = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
    for (var entry : data.entrySet()) {
      var animation = entry.getValue().getAsJsonObject();
      var bones = animation.getAsJsonObject("bones");
      if (bones == null || !bones.has("soft_body")) continue;
      var body = bones.getAsJsonObject("soft_body");
      if (!body.has("rotation")) continue;
      var rotation = body.get("rotation");
      var frames = new TreeMap<Double, float[]>();
      if (rotation.isJsonArray()) frames.put(0., vector(rotation.getAsJsonArray()));
      else
        for (var key : rotation.getAsJsonObject().entrySet())
          frames.put(Double.parseDouble(key.getKey()), vector(key.getValue().getAsJsonArray()));
      result.put(
          entry.getKey(),
          new Clip(
              animation.get("animation_length").getAsDouble(),
              animation.has("loop")
                  && animation.get("loop").isJsonPrimitive()
                  && animation.get("loop").getAsString().equals("true"),
              frames.keySet().stream().mapToDouble(Double::doubleValue).toArray(),
              frames.values().toArray(float[][]::new)));
    }
    return Map.copyOf(result);
  }

  private static float[] vector(JsonArray v) {
    return new float[] {v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat()};
  }

  public static void reload(ResourceManager resources) {
    BivalveAssemblyMotion.resources = resources;
    supports.clear();
    try (var reader =
        resources.openAsReader(
            ResourceLocation.parse("taremon_shores:animations/bivalve_body.animation.json"))) {
      clips = parse(reader);
    } catch (IOException ex) {
      throw new IllegalStateException("Missing bivalve assembly animation", ex);
    }
  }

  public static Rotation sample(String clip, double seconds) {
    if (clips == null)
      try (var reader =
          new InputStreamReader(
              Objects.requireNonNull(
                  BivalveAssemblyMotion.class.getResourceAsStream(
                      "/assets/taremon_shores/animations/bivalve_body.animation.json")),
              java.nio.charset.StandardCharsets.UTF_8)) {
        clips = parse(reader);
      } catch (IOException ex) {
        throw new IllegalStateException(ex);
      }
    var track = clips.get(clip);
    if (track == null) return ZERO;
    double t =
        track.loop && track.length > 0
            ? Math.max(0, seconds) % track.length
            : Math.max(0, Math.min(track.length, seconds));
    int hi = 0;
    while (hi < track.times.length - 1 && track.times[hi] < t) hi++;
    int lo = Math.max(0, hi - 1);
    double d = track.times[hi] - track.times[lo];
    float f = d == 0 ? 0 : (float) Math.max(0, Math.min(1, (t - track.times[lo]) / d));
    var a = track.angles[lo];
    var b = track.angles[hi];
    return new Rotation(
        a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f);
  }

  /** A completed calcified cavity limits tissue translation without scaling its voxels. */
  public static float containedY(ShoreMorph morph, float authored) {
    return morph == ShoreMorph.CLAM || morph == ShoreMorph.MUSSEL ? 0 : Math.max(0, authored);
  }

  public static float containedZ(ShoreMorph morph, float authored) {
    return morph == ShoreMorph.MUSSEL
        ? 0
        : morph == ShoreMorph.CLAM || morph == ShoreMorph.URCHIN ? Math.min(0, authored) : authored;
  }

  public static boolean active(ArticulatedBody e) {
    return !e.babyVisual() && e.morph().bivalve() && e.completeShellVisual();
  }

  /** Cached support hulls avoid scanning shell fragments in the render loop. */
  public static float lift(String kind, Rotation r, float pivotY, float pivotZ) {
    var support = support(kind);
    var m = matrix(r);
    float low = Float.POSITIVE_INFINITY;
    var points =
        Math.abs(m.m01()) < 1e-7 ? support.yz : Math.abs(m.m21()) < 1e-7 ? support.xy : support.all;
    for (var q : points)
      low =
          Math.min(
              low, m.m01() * q.x + m.m11() * (q.y - pivotY) + m.m21() * (q.z - pivotZ) + pivotY);
    return Math.max(0, support.floor - low);
  }

  public static Matrix3f matrix(Rotation r) {
    return new Matrix3f()
        .rotateZ((float) Math.toRadians(r.z))
        .rotateY((float) Math.toRadians(-r.y))
        .rotateX((float) Math.toRadians(-r.x));
  }

  public static void apply(ArticulatedBody e, PoseStack p, float partial) {
    if (!active(e)) return;
    var r = sample(e.animation(), (e.visualStateAge() + partial * e.simulationSpeed()) / 20.);
    if (r.x == 0 && r.y == 0 && r.z == 0) return;
    var fit = com.taremon.shores.ecology.MorphFit.of(e.morph());
    float frame = com.taremon.shores.ecology.MorphFit.nativeFrame(e.morph());
    float y = (e.morph() == ShoreMorph.RAZOR_LIMPET ? 2f / 16 : 1f / 16) + fit.bodyY() * frame;
    float z = (e.morph() == ShoreMorph.RAZOR_LIMPET ? 12f / 16 : 8f / 16) + fit.bodyZ() * frame;
    String kind =
        com.taremon.shores.genetics.ShellPhenotypes.geometryKind(
            e.morph().shell,
            Character.toString((char) ('A' + Math.floorMod(e.visualPhenotype(), 26))));
    p.translate(0, lift(kind, r, y, z), 0);
    p.translate(0, y, z);
    p.mulPose(new org.joml.Quaternionf().setFromNormalized(matrix(r)));
    p.translate(0, -y, -z);
  }

  private BivalveAssemblyMotion() {}
}
