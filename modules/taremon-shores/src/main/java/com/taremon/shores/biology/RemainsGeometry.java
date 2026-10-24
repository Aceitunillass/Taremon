package com.taremon.shores.biology;

import com.taremon.shores.entity.CarcassEntity;
import com.taremon.shores.ecology.*;
import net.minecraft.world.phys.*;
import com.google.gson.*;
import java.util.*;

/** Read-only native mesh bounds, shared by renderer and collision. No living-body boxes for flat remains. */
public final class RemainsGeometry {
  public static String key(CarcassEntity c) {
    if (c.fauna().equals("seahorse") && !c.baby())
      return "seahorse_form_"
          + com.taremon.shores.ecology.CnidarianAppearance.pattern(c.visualPhenotype());
    if (!c.fauna().isEmpty()) return c.fauna() + (c.baby() ? "_baby" : "");
    if (c.gull()) return c.baby() ? "gull_baby" : "gull";
    return c.baby()
        ? "baby/" + com.taremon.shores.biology.BabyVisual.of(c.morph()).name()
        : c.morph().model;
  }

  public static String model(CarcassEntity c) {
    if (!c.skeleton() && c.fauna().equals("reef_echinoderm"))
      return "geo/carcass/reef_echinoderm"
          + (c.baby() ? "_baby" : "")
          + "_p"
          + Math.floorMod(c.visualPhenotype(), 26)
          + ".geo.json";
    if (!c.skeleton() && c.nativeFaunaGeometry() && c.fauna().startsWith("zooid"))
      return "geo/carcass/"
          + c.fauna()
          + (c.baby() ? "_baby" : "")
          + "_p"
          + Math.floorMod(c.visualPhenotype() % 32, 26)
          + ".geo.json";
    if (!c.skeleton() && c.fauna().equals("cnidarian_jellyfish"))
      return "geo/carcass/cnidarian_jellyfish_v"
          + Math.floorMod(c.visualPhenotype() % 32, 26)
          + ".geo.json";
    if (!c.skeleton() && !c.baby() && c.fauna().equals("shore_crab"))
      return "geo/carcass/shore_crab_p" + Math.floorMod(c.visualPhenotype() % 32, 26) + ".geo.json";
    if (!c.skeleton()
        && !c.baby()
        && c.fauna().isEmpty()
        && c.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB)
      return "geo/carcass/hermit_crab_body_p"
          + Math.floorMod(c.visualPhenotype() % 32, 26)
          + ".geo.json";
    if (!c.skeleton()
        && c.nativeFaunaGeometry()
        && !c.baby()
        && !c.fauna().startsWith("zooid")
        && !c.fauna().startsWith("barnacle"))
      return "geo/carcass/"
          + c.fauna()
          + "_p"
          + Math.floorMod(c.visualPhenotype() % 32, 26)
          + ".geo.json";
    if (c.skeleton()) return "geo/remains/" + key(c) + ".geo.json";
    if (c.fauna().equals("seahorse") && !c.baby())
      return "geo/carcass/seahorse_form_"
          + com.taremon.shores.ecology.CnidarianAppearance.pattern(c.visualPhenotype())
          + ".geo.json";
    if (c.small() && c.fauna().equals("boring_sponge"))
      return "geo/carcass/boring_sponge_propagule.geo.json";
    if (!c.fauna().isEmpty())
      return "geo/carcass/" + c.fauna() + (c.baby() ? "_baby" : "") + ".geo.json";
    return c.gull()
        ? "geo/carcass/" + (c.baby() ? "gull_baby" : "gull") + ".geo.json"
        : com.taremon.shores.biology.BabyVisual.model(c.morph(), c.baby(), true);
  }

  public record Shape(AABB mesh, double scale, double[] pose) {
    public Vec3 normalization() {
      return new Vec3(-(mesh.minX + mesh.maxX) / 2, -mesh.minY, -(mesh.minZ + mesh.maxZ) / 2);
    }

    public AABB at(Vec3 p, float yaw) {
      double x = (mesh.maxX - mesh.minX) / 2,
          z = (mesh.maxZ - mesh.minZ) / 2,
          a = Math.toRadians(yaw),
          c = Math.abs(Math.cos(a)),
          s = Math.abs(Math.sin(a));
      return new AABB(
          p.x - Math.max(1. / 32, x * c + z * s),
          p.y,
          p.z - Math.max(1. / 32, x * s + z * c),
          p.x + Math.max(1. / 32, x * c + z * s),
          p.y + Math.max(1. / 16, mesh.maxY - mesh.minY),
          p.z + Math.max(1. / 32, x * s + z * c));
    }
  }

  private static JsonObject meshes, poses;

  private static JsonObject read(String file) {
    try (var r =
        new java.io.InputStreamReader(
            java.util.Objects.requireNonNull(
                RemainsGeometry.class.getResourceAsStream(
                    "/assets/taremon_shores/biology/" + file)))) {
      return JsonParser.parseReader(r).getAsJsonObject();
    } catch (Exception e) {
      throw new IllegalStateException("Missing authoritative remains geometry " + file, e);
    }
  }

  public static Shape shape(CarcassEntity e) {
    if (meshes == null) {
      meshes = read("remains_bounds.json");
      poses = read("carcass_pose.json");
    }
    String model = model(e);
    var nativeBones = meshes.getAsJsonObject(model);
    if (nativeBones == null)
      throw new IllegalStateException("No native collision descriptor for " + model);
    String poseKey = (e.skeleton() ? "remains/" : "carcass/") + key(e);
    var a = poses.getAsJsonArray(poseKey);
    double[] pose =
        a == null
            ? new double[] {0, .01, 0, 0}
            : new double[] {
              a.get(0).getAsDouble(),
              a.get(1).getAsDouble(),
              a.get(2).getAsDouble(),
              a.get(3).getAsDouble()
            };
    double scale =
        !e.skeleton() && !e.gull() && !e.baby() && e.fauna().isEmpty()
            ? (e.morph() == ShoreMorph.HERMIT_CRAB ? 1 : MorphFit.bodyScale(e.morph()))
            : 1;
    double bake =
        !e.skeleton() && !e.baby() && e.fauna().isEmpty() ? MorphFit.nativeFrame(e.morph()) : 1;
    double rad = Math.toRadians(pose[3]), co = Math.cos(rad), si = Math.sin(rad);
    AABB bound = null;
    for (var entry : nativeBones.entrySet()) {
      if (e.skeleton()
          && entry.getKey().startsWith("part_")
          && !RemainsDecay.part(
              e.getUUID().getLeastSignificantBits(), Integer.parseInt(entry.getKey().substring(5))))
        continue;
      var b = entry.getValue().getAsJsonArray();
      for (int i = 0; i < 8; i++) {
        double x = b.get((i & 1) == 0 ? 0 : 3).getAsDouble(),
            y = b.get((i & 2) == 0 ? 1 : 4).getAsDouble(),
            z = b.get((i & 4) == 0 ? 2 : 5).getAsDouble();
        var v =
            new Vec3(
                (x + pose[0] * bake) * scale,
                (y * co - z * si + pose[1] * bake) * scale,
                (y * si + z * co + pose[2] * bake) * scale);
        if (e.fauna().equals("reef_echinoderm") && !e.reefUnits().isEmpty())
          for (var u : e.reefUnits()) {
            var p = v.add(u.x() * .25, u.y() * .25, u.z() * .25);
            var box = new AABB(p, p);
            bound = bound == null ? box : bound.minmax(box);
          }
        else {
          var box = new AABB(v, v);
          bound = bound == null ? box : bound.minmax(box);
        }
      }
    }
    if (bound == null) bound = new AABB(-.03125, 0, -.03125, .03125, .0625, .03125);
    return new Shape(bound, scale, pose);
  }

  private RemainsGeometry() {}
}
