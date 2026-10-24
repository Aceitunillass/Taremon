package com.taremon.shores.biology;

import java.util.*;

/** Stable per-clutch geometry; motion uses simulation time, never per-frame randomness. */
public final class ReproductionVisual {
  public record Pixel(float x, float y, float z, int color) {}

  public record Sheet(float[] xyz, int color) {}

  public static float emissionRadius(String morph) {
    return switch (morph) {
      case "URCHIN" -> 1.45f;
      case "MUREX" -> 1.22f;
      case "CHONKY_SHRIMP" -> .85f;
      case "HERMIT_CRAB", "TURBAN_SNAIL" -> .65f;
      case "SHORE_CRAB" -> .7f;
      case "SEA_STAR" -> .55f;
      case "SEA_CUCUMBER" -> .45f;
      case "SEAHORSE" -> .32f;
      case "ANEMONE", "JELLYFISH" -> .3f;
      default -> .20f;
    };
  }

  public static List<Pixel> eggs(int kind, int count, float progress) {
    return eggs(kind, count, progress, 0);
  }

  public static List<Pixel> eggs(int kind, int count, float progress, long seed) {
    var out = new ArrayList<Pixel>();
    if (kind == BroodRecord.Kind.HAGFISH.ordinal()) {
      for (int egg = 0; egg < Math.min(4, count); egg++)
        for (int z = -2; z <= 2; z++)
          for (int x = -1; x <= 1; x++)
            for (int y = 0; y < 2; y++) {
              if (Math.abs(z) == 2 && Math.abs(x) == 1) continue;
              out.add(
                  new Pixel(
                      (egg * 4 + x - 2) / 16f, y / 16f, z / 16f, y == 0 ? 0xC5B394 : 0xE9D9B8));
            }
      return List.copyOf(out);
    }
    var used = new HashSet<String>();
    var random = new Random(0xB100D13L + kind * 931L + count * 17L + seed);
    int total = Math.max(0, Math.min(24, count)) * 4;
    for (int i = 0; i < total; i++) {
      int x, z, y;
      do {
        x = random.nextInt(kind == 2 ? 7 : 5) - (kind == 2 ? 3 : 2);
        z = random.nextInt(kind == 3 ? 7 : 5) - (kind == 3 ? 3 : 2);
        y = kind == 2 && total <= 35 ? 0 : random.nextInt(Math.max(2, (total + 24) / 25));
      } while (!used.add(x + ":" + y + ":" + z));
      int base =
          kind == 2
              ? BiologyVisuals.lerp(0xEC9C42, 0xCD7144, progress)
              : kind == 3 ? 0xEFAD68 : 0xEBD57C;
      int color =
          BiologyVisuals.lerp(base, i % 3 == 0 ? 0xFFF1D1 : 0xB07843, i % 3 == 0 ? .12 : .035);
      out.add(new Pixel(x / 16f, y / 16f, z / 16f, color));
    }
    return List.copyOf(out);
  }

  public static List<Sheet> eggFilaments(int kind, int count) {
    if (kind != BroodRecord.Kind.HAGFISH.ordinal()) return List.of();
    var out = new ArrayList<Sheet>();
    for (int egg = 0; egg < Math.min(4, count); egg++)
      for (int side : new int[] {-1, 1}) {
        float x = (egg * 4 - 2) / 16f, z = side * 3 / 16f, d = 1 / 16f;
        out.add(
            new Sheet(
                new float[] {
                  x, 0, z, x + d, 0, z, x + d, 0, z + side * 2 * d, x, 0, z + side * 2 * d
                },
                0xD4C6A6));
      }
    return List.copyOf(out);
  }

  /** Kept as a compatibility sampling API; runtime draws flat sheets, not these as cubes. */
  public static List<Pixel> emission(double time) {
    return emission(time, .10f);
  }

  public static List<Pixel> emission(double time, float radius) {
    var out = new ArrayList<Pixel>();
    for (int i = 0; i < 24; i++) {
      double t = ((time * .012 + i * .0618) % 1 + 1) % 1, angle = i * 2.399963 + time * .025;
      float r = (float) (radius + t * .65);
      out.add(
          new Pixel(
              (float) Math.cos(angle) * r,
              (float) (.12 + t * .52),
              (float) Math.sin(angle) * r,
              0xFFF4D2));
    }
    return List.copyOf(out);
  }

  public static List<Sheet> emissionSheets(double time, float radius) {
    var out = new ArrayList<Sheet>();
    var pixels = emission(time, radius);
    for (int i = 0; i < pixels.size(); i++) {
      var p = pixels.get(i);
      double yaw = i * 2.399963 + time * .03, tilt = Math.sin(time * .035 + i) * .65;
      float w = 1f / 16, h = 1f / 16;
      float[] xyz = new float[12];
      float[][] corners = {{-w / 2, -h / 2}, {w / 2, -h / 2}, {w / 2, h / 2}, {-w / 2, h / 2}};
      for (int j = 0; j < 4; j++) {
        float X = corners[j][0], Y = corners[j][1];
        xyz[j * 3] = p.x + (float) (Math.cos(yaw) * X + Math.sin(yaw) * Math.sin(tilt) * Y);
        xyz[j * 3 + 1] = p.y + (float) (Math.cos(tilt) * Y);
        xyz[j * 3 + 2] = p.z + (float) (-Math.sin(yaw) * X + Math.cos(yaw) * Math.sin(tilt) * Y);
      }
      out.add(new Sheet(xyz, p.color));
    }
    return List.copyOf(out);
  }
}
