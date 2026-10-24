package com.taremon.shores.biology;

import java.util.*;

/** Seeded, connected growth prefixes. Every unit remains exactly 1/4 block. */
public final class CoralShape {
  public record Unit(int x, int y, int z) {}

  private static final Map<Long, List<Unit>> CACHE =
      new LinkedHashMap<>(128, .75f, true) {
        protected boolean removeEldestEntry(Map.Entry<Long, List<Unit>> e) {
          return size() > 1024;
        }
      };

  public static synchronized List<Unit> units(long seed) {
    return CACHE.computeIfAbsent(seed, CoralShape::build);
  }

  private static List<Unit> build(long seed) {
    var random = new Random(seed);
    int style = Math.floorMod(seed, 3);
    var units = new ArrayList<Unit>();
    units.add(new Unit(0, 0, 0));
    var used = new HashSet<Unit>(units);
    int[][] dirs = {{0, 1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}};
    while (units.size() < 12) {
      var candidates = new ArrayList<Unit>();
      var weights = new ArrayList<Double>();
      for (var u : units)
        for (var d : dirs) {
          var n = new Unit(u.x + d[0], u.y + d[1], u.z + d[2]);
          if (Math.abs(n.x) > 1
              || Math.abs(n.z) > 1
              || n.y < 0
              || n.y > (style == 0 ? 4 : style == 1 ? 2 : 3)
              || used.contains(n)) continue;
          double weight =
              style == 0
                  ? (d[1] > 0 ? 3 : 1)
                  : style == 1 ? (n.y == 0 ? 3 : 1) : (n.z == 0 ? 4 : 1);
          candidates.add(n);
          weights.add(weight);
        }
      double total = weights.stream().mapToDouble(Double::doubleValue).sum(),
          roll = random.nextDouble() * total;
      int selected = 0;
      for (int i = 0; i < weights.size(); i++) {
        roll -= weights.get(i);
        if (roll < 0) {
          selected = i;
          break;
        }
      }
      var n = candidates.get(selected);
      units.add(n);
      used.add(n);
    }
    return List.copyOf(units);
  }

  public static float offsetX(long seed) {
    return (Math.floorMod(seed, 5) - 2) / 16f;
  }

  public static float offsetZ(long seed) {
    return (Math.floorMod(seed >>> 8, 5) - 2) / 16f;
  }
}
