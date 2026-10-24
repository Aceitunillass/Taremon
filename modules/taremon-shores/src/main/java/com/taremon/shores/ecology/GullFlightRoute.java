package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Bounded species route proposals; the existing aerial controller validates every physical step. */
public final class GullFlightRoute {
  public enum Pattern {
    STRAIGHT,
    DIAGONAL,
    ZIGZAG,
    CIRCLE,
    ARC,
    RANDOM
  }

  public static List<Vec3> propose(
      Vec3 origin, double radius, long seed, Pattern pattern, boolean shortFlight) {
    var random = new Random(seed);
    double angle = random.nextDouble() * Math.PI * 2;
    int count = shortFlight ? 4 : 8;
    var points = new ArrayList<Vec3>();
    for (int i = 0; i < count; i++) {
      double u = (i + 1.) / count, x, z;
      switch (pattern) {
        case STRAIGHT -> {
          x = radius * (2 * u - 1);
          z = 0;
        }
        case DIAGONAL -> {
          x = radius * (2 * u - 1);
          z = x * .75;
        }
        case ZIGZAG -> {
          x = radius * (2 * u - 1);
          z = (i % 2 == 0 ? 1 : -1) * radius * .45;
        }
        case CIRCLE -> {
          x = Math.cos(u * Math.PI * 2) * radius;
          z = Math.sin(u * Math.PI * 2) * radius;
        }
        case ARC -> {
          x = Math.cos(u * Math.PI) * radius;
          z = Math.sin(u * Math.PI) * radius;
        }
        default -> {
          x = (random.nextDouble() * 2 - 1) * radius;
          z = (random.nextDouble() * 2 - 1) * radius;
        }
      }
      double dx = x * Math.cos(angle) - z * Math.sin(angle),
          dz = x * Math.sin(angle) + z * Math.cos(angle);
      points.add(origin.add(dx, 2 + Math.sin(u * Math.PI * 2) * .6, dz));
    }
    return List.copyOf(points);
  }

  private GullFlightRoute() {}
}
