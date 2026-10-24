package com.taremon.shores.biology;

import java.util.*;

/** Stable blue-noise cloud of native pixel tetrominoes, never a cell-aligned lattice. */
public final class SymbiontCloud {
  public record Particle(double x, double y, double z, double yaw, double phase, int shape) {}

  public static final int[][][] SHAPES = {
    {{0, 0}, {1, 0}, {1, 1}, {1, 2}},
    {{0, 0}, {1, 0}, {2, 0}, {1, 1}},
    {{0, 0}, {1, 0}, {1, 1}, {2, 1}},
    {{0, 0}, {1, 0}, {0, 1}, {1, 1}},
    {{0, 0}, {0, 1}, {0, 2}, {0, 3}}
  };
  public static final double[] CENTER_X = {1, 1.5, 1.5, 1, .5}, CENTER_Y = {1.5, 1, 1, 1, 2};

  public static List<Particle> layout(UUID id) {
    var random = new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits());
    var out = new ArrayList<Particle>();
    for (int tries = 0; out.size() < 12 && tries < 4096; tries++) {
      double x = random.nextDouble() * .8 - .4,
          y = random.nextDouble() * .8 + .05,
          z = random.nextDouble() * .8 - .4;
      if (out.stream()
          .anyMatch(
              p -> Math.pow(p.x - x, 2) + Math.pow(p.y - y, 2) + Math.pow(p.z - z, 2) < .3 * .3))
        continue;
      out.add(
          new Particle(
              x,
              y,
              z,
              random.nextDouble() * Math.PI * 2,
              random.nextDouble() * Math.PI * 2,
              random.nextInt(SHAPES.length)));
    }
    return List.copyOf(out);
  }

  private SymbiontCloud() {}
}
