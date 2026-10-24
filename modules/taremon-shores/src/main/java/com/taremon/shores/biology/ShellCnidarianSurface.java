package com.taremon.shores.biology;

import com.google.gson.*;
import java.util.*;
import java.io.*;
import com.taremon.shores.entity.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.*;

/** Canonical native shell faces. Socket identity survives NBT, fragment loss and carried rendering. */
public final class ShellCnidarianSurface {
  public record Socket(int voxel, int face) {}

  public record Surface(Socket socket, Vec3 point, Vec3 normal, int hiddenBy, boolean upper) {}

  private static final Map<String, List<Surface>> CACHE =
      new java.util.concurrent.ConcurrentHashMap<>();
  private static final Map<String, Map<Socket, Surface>> INDEX =
      new java.util.concurrent.ConcurrentHashMap<>();

  private ShellCnidarianSurface() {}

  private static String key(JsonObject v, double dx, double dy, double dz) {
    var p = v.getAsJsonArray("from");
    return v.get("source").getAsInt()
        + ":"
        + Math.round((p.get(0).getAsDouble() + dx) * 10000)
        + ":"
        + Math.round((p.get(1).getAsDouble() + dy) * 10000)
        + ":"
        + Math.round((p.get(2).getAsDouble() + dz) * 10000);
  }

  private static Vec3 rotate(Vec3 c, JsonArray r) {
    double[] v = {c.x, c.y, c.z};
    for (int axis = 0; axis < 3; axis++) {
      int a = (axis + 1) % 3, b = (axis + 2) % 3;
      double angle = Math.toRadians(r.get(axis).getAsDouble()), x = v[a], y = v[b];
      v[a] = x * Math.cos(angle) - y * Math.sin(angle);
      v[b] = x * Math.sin(angle) + y * Math.cos(angle);
    }
    return new Vec3(v[0], v[1], v[2]);
  }

  public static List<Surface> all(String kind) {
    return CACHE.computeIfAbsent(
        kind,
        k -> {
          try (var in =
              ShellCnidarianSurface.class.getResourceAsStream(
                  "/assets/taremon_shores/shell_growth/" + k + ".json")) {
            var rows =
                JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in)))
                    .getAsJsonObject()
                    .getAsJsonArray("voxels");
            var neighbors = new HashMap<String, Integer>();
            for (int i = 0; i < rows.size(); i++)
              neighbors.put(key(rows.get(i).getAsJsonObject(), 0, 0, 0), i);
            var out = new ArrayList<Surface>();
            for (int i = 0; i < rows.size(); i++) {
              var v = rows.get(i).getAsJsonObject();
              if (v.has("pearl") && v.get("pearl").getAsBoolean()) continue;
              var from = v.getAsJsonArray("from");
              var to = v.getAsJsonArray("to");
              var pivot = v.getAsJsonArray("pivot");
              var rot = v.getAsJsonArray("rotation");
              double[] center = new double[3], size = new double[3];
              boolean solid = true;
              for (int a = 0; a < 3; a++) {
                center[a] = (from.get(a).getAsDouble() + to.get(a).getAsDouble()) * .5;
                size[a] = to.get(a).getAsDouble() - from.get(a).getAsDouble();
                solid &= size[a] > 0;
              }
              if (!solid) continue;
              var pv =
                  new Vec3(
                      pivot.get(0).getAsDouble(),
                      pivot.get(1).getAsDouble(),
                      pivot.get(2).getAsDouble());
              for (var face : Direction.values()) {
                String name = face.getName();
                if (!v.getAsJsonObject("uv").has(name)) continue;
                var normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
                var raw =
                    new Vec3(
                        center[0] + normal.x * size[0] * .5,
                        center[1] + normal.y * size[1] * .5,
                        center[2] + normal.z * size[2] * .5);
                var n = rotate(normal, rot);
                var point =
                    rotate(raw.subtract(pv), rot)
                        .add(pv)
                        .scale(1. / 16)
                        .add(-.5, 0, -.5)
                        .add(n.scale(.002));
                int hidden = neighbors.getOrDefault(key(v, normal.x, normal.y, normal.z), -1);
                out.add(
                    new Surface(
                        new Socket(i, face.ordinal()),
                        point,
                        n,
                        hidden,
                        v.has("upper") && v.get("upper").getAsBoolean()));
              }
            }
            return List.copyOf(out);
          } catch (IOException e) {
            throw new IllegalStateException(k, e);
          }
        });
  }

  public static Surface get(String kind, Socket s) {
    return INDEX
        .computeIfAbsent(
            kind,
            k -> {
              var map = new HashMap<Socket, Surface>();
              for (var face : all(k)) map.put(face.socket, face);
              return Map.copyOf(map);
            })
        .get(s);
  }

  public static boolean present(ShellEntity shell, Surface s) {
    return s != null
        && shell.fragmentPresent(s.socket.voxel)
        && (s.hiddenBy < 0 || !shell.fragmentPresent(s.hiddenBy));
  }

  public static List<Surface> exposed(ShellEntity shell) {
    return all(shell.kind()).stream()
        .filter(s -> present(shell, s))
        .sorted(
            Comparator.comparingDouble((Surface s) -> s.normal.y)
                .reversed()
                .thenComparingDouble(s -> -s.point.y))
        .toList();
  }

  /** Mirrors the existing shell renderer at the current server pose; sockets stay canonical in NBT. */
  public static Vec3 worldPoint(ShellEntity shell, Surface surface) {
    Vec3 p = surface.point();
    var owner = shell.level().getEntity(shell.ownerId()) instanceof ArticulatedBody c ? c : null;
    if (surface.upper()
        && shell.kind().contains("shell")
        && (shell.kind().contains("clam")
            || shell.kind().contains("mussel")
            || shell.kind().contains("oyster"))) {
      var hinge = hinge(shell.kind()).add(-.5, 0, -.5);
      p = rotateX(p.subtract(hinge), 42 * shell.open).add(hinge);
    }
    if (owner != null) {
      if (owner.morph() == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB) {
        if (shell.fit().flipX() != 0)
          p = rotateX(p.add(0, -6 / 16., 0), shell.fit().flipX()).add(0, 6 / 16., 0);
        p = rotateX(p.add(0, -1 / 16., 0), 10).add(0, 0, -.5 / 16.);
      }
      if (!owner.babyVisual() && owner.morph() == com.taremon.shores.ecology.ShoreMorph.MUSSEL) {
        double angle = owner.uprightAngle(1), fraction = angle / 90.;
        p =
            rotateX(p.add(0, -.25, -9 / 16.), angle)
                .add(0, .25 - .25 * fraction, 9 / 16. - 9 / 16. * fraction);
      }
      if (owner.babyVisual() && owner.morph() == com.taremon.shores.ecology.ShoreMorph.RAZOR_LIMPET)
        p = rotateX(p.add(0, 0, -1 / 16.), 90).add(0, 3 / 16., 0);
      p = p.add(0, -owner.burialDepth(), 0);
    }
    double yaw = owner == null ? shell.getYRot() : owner.yBodyRot;
    double angle = Math.toRadians(180 - yaw), cos = Math.cos(angle), sin = Math.sin(angle);
    p = new Vec3(p.x * cos + p.z * sin, p.y, p.z * cos - p.x * sin);
    Vec3 origin =
        owner == null
            ? shell.position()
            : owner
                .position()
                .add(
                    0,
                    owner.babyVisual()
                        ? 0
                        : com.taremon.shores.ecology.MorphFit.of(owner.morph()).shellAttachY(),
                    0);
    return p.add(origin);
  }

  private static Vec3 rotateX(Vec3 p, double degrees) {
    double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a);
    return new Vec3(p.x, p.y * c - p.z * s, p.y * s + p.z * c);
  }

  private static final Map<String, Vec3> HINGES = new java.util.concurrent.ConcurrentHashMap<>();

  private static Vec3 hinge(String kind) {
    return HINGES.computeIfAbsent(
        kind,
        k -> {
          try (var in =
              ShellCnidarianSurface.class.getResourceAsStream(
                  "/assets/taremon_shores/shell_growth/" + k + ".json")) {
            var h =
                JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in)))
                    .getAsJsonObject()
                    .getAsJsonArray("hinge");
            return new Vec3(
                h.get(0).getAsDouble() / 16,
                h.get(1).getAsDouble() / 16,
                h.get(2).getAsDouble() / 16);
          } catch (IOException ex) {
            throw new IllegalStateException(k, ex);
          }
        });
  }

  public static boolean spaced(Surface a, Surface b, double spacing) {
    return a.point.distanceToSqr(b.point) >= spacing * spacing - 1e-9;
  }
}
