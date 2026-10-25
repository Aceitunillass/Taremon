package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.google.gson.*;
import java.io.*;
import java.util.*;

/** Geometry-derived anchors, cached once. No new persisted state or changed canonical indices. */
public final class ShellSupports {
  private static final Map<String, int[]> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

  private ShellSupports() {}

  public static int parent(String kind, int index) {
    var parents = CACHE.computeIfAbsent(kind, ShellSupports::load);
    return index >= 0 && index < parents.length ? parents[index] : -1;
  }

  private static int[] load(String kind) {
    var geometry = ShellGeometry.voxels(kind);
    int[] parents = new int[geometry.size()];
    Arrays.fill(parents, -1);
    if (!Set.of(
            "murex_shell",
            "banded_dye_murex",
            "spiny_dye_murex",
            "dog_winkle_shell",
            "baby_murex_shell")
        .contains(kind)) return parents;
    try (var in =
        ShellSupports.class.getResourceAsStream(
            "/assets/taremon_shores/shell_growth/" + kind + ".json")) {
      String path = "/assets/taremon_shores/shell_growth/" + kind + ".json";
      if (in == null) throw new IOException("Missing shell support resource: " + path);
      var raw = ShellResourceDocument.read(
          new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), path);
      if (raw.size() != geometry.size())
        throw new IllegalArgumentException("Shell support/geometry voxel count mismatch: " + path);
      int[] source = new int[raw.size()];
      boolean[] detail = new boolean[raw.size()];
      for (int i = 0; i < raw.size(); i++) {
        var v = raw.get(i).getAsJsonObject();
        source[i] = v.get("source").getAsInt();
        var a = v.getAsJsonArray("from");
        var b = v.getAsJsonArray("to");
        detail[i] = source[i] != 0;
        for (int axis = 0; axis < 3; axis++)
          detail[i] |= a.get(axis).getAsDouble() == b.get(axis).getAsDouble();
      }
      // Each independent spine source attaches at its closest real contact with the core.
      for (int s : Arrays.stream(source).distinct().filter(v -> v != 0).toArray()) {
        int root = -1, anchor = -1;
        double best = Double.POSITIVE_INFINITY;
        for (var v : geometry)
          if (source[v.index()] == s)
            for (var core : geometry)
              if (!detail[core.index()] && !core.pearl()) {
                double d = distance(v, core);
                if (d < best) {
                  best = d;
                  root = v.index();
                  anchor = core.index();
                }
              }
        if (root < 0) continue;
        parents[root] = anchor;
        var pending = new HashSet<Integer>();
        for (var v : geometry)
          if (source[v.index()] == s && v.index() != root) pending.add(v.index());
        var attached = new ArrayList<Integer>();
        attached.add(root);
        while (!pending.isEmpty()) {
          int child = -1, support = -1;
          best = Double.POSITIVE_INFINITY;
          for (int i : pending)
            for (int j : attached) {
              double d = distance(geometry.get(i), geometry.get(j));
              if (d < best) {
                best = d;
                child = i;
                support = j;
              }
            }
          parents[child] = support;
          pending.remove(child);
          attached.add(child);
        }
      }
      // Thick radial protrusions in the original source attach towards the shell body.
      for (var v : geometry)
        if (!detail[v.index()] && Math.hypot(v.x(), v.z()) > .55 && v.y() < .8) {
          double radius = Math.hypot(v.x(), v.z()), best = Double.POSITIVE_INFINITY;
          for (var core : geometry)
            if (!detail[core.index()]
                && Math.hypot(core.x(), core.z()) < radius - .01
                && Math.abs(core.y() - v.y()) < .04) {
              double d = distance(v, core);
              if (d < best) {
                best = d;
                parents[v.index()] = core.index();
              }
            }
        }
      return parents;
    } catch (IOException e) {
      throw new IllegalStateException("Cannot load shell support resource: /assets/taremon_shores/shell_growth/" + kind + ".json", e);
    }
  }

  private static double distance(ShellGeometry.Voxel a, ShellGeometry.Voxel b) {
    return Math.pow(a.x() - b.x(), 2) + Math.pow(a.y() - b.y(), 2) + Math.pow(a.z() - b.z(), 2);
  }

  public static List<Integer> remove(
      String kind, ShellVoxelState mask, int step, Collection<Integer> hits) {
    var removed = new ArrayList<Integer>();
    for (int i : hits) if (mask.remove(i, step)) removed.add(i);
    boolean changed;
    do {
      changed = false;
      for (int i = 0; i < step; i++) {
        int p = parent(kind, i);
        if (p >= 0 && p < step && mask.present(i, step) && !mask.present(p, step)) {
          mask.remove(i, step);
          removed.add(i);
          changed = true;
        }
      }
    } while (changed);
    return List.copyOf(removed);
  }
}
