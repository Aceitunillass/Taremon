package com.taremon.anchorlib.environmentmodule.client;

/** Vanilla's weighted fluid corners, sampled only when the cached terrain changes. NE, NW, SW, SE. */
final class WaveWaterSurface {
  static float corner(float center, float a, float b, float diagonal) {
    if (center >= 1 || a >= 1 || b >= 1) return 1;
    float total = 0, weight = 0;
    if (a > 0 || b > 0) {
      if (diagonal >= 1) return 1;
      if (diagonal >= .8f) {
        total += diagonal * 10;
        weight += 10;
      } else if (diagonal >= 0) {
        total += diagonal;
        weight++;
      }
    }
    if (center >= .8f) {
      total += center * 10;
      weight += 10;
    } else if (center >= 0) {
      total += center;
      weight++;
    }
    if (b >= .8f) {
      total += b * 10;
      weight += 10;
    } else if (b >= 0) {
      total += b;
      weight++;
    }
    if (a >= .8f) {
      total += a * 10;
      weight += 10;
    } else if (a >= 0) {
      total += a;
      weight++;
    }
    return total / weight;
  }

  static int first(int face) {
    return switch (face) {
      case 0 -> 1;
      case 1 -> 3;
      case 2 -> 2;
      default -> 0;
    };
  }

  static int second(int face) {
    return switch (face) {
      case 0 -> 0;
      case 1 -> 2;
      case 2 -> 1;
      default -> 3;
    };
  }
}
