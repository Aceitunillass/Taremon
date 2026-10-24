package com.taremon.anchorlib.psychology;

import java.nio.file.*;
import java.util.Properties;

/** Gameplay calibration, not empirical animal constants. */
public final class LearningPolicy {
  private LearningPolicy() {}

  public static double influence = .32, socialConfidence = .65, careConfidence = .85;
  public static long placeMemoryTicks = 11200, conductHalfLifeTicks = 44800;

  public static void load(Path file) {
    try {
      var p = new Properties();
      if (Files.exists(file)) {
        try (var in = Files.newInputStream(file)) {
          p.load(in);
        }
      } else {
        Files.createDirectories(file.toAbsolutePath().getParent());
        p.setProperty("influence", "0.32");
        p.setProperty("socialConfidence", "0.65");
        p.setProperty("careConfidence", "0.85");
        p.setProperty("placeMemoryTicks", "11200");
        p.setProperty("conductHalfLifeTicks", "44800");
        try (var out = Files.newOutputStream(file)) {
          p.store(out, "Bounded gameplay parameters, not empirical zoological measurements");
        }
      }
      influence = number(p, "influence", .32, 0, .5);
      socialConfidence = number(p, "socialConfidence", .65, .05, .9);
      careConfidence = number(p, "careConfidence", .85, Math.min(1, socialConfidence + .05), 1);
      placeMemoryTicks = (long) number(p, "placeMemoryTicks", 11200, 560, 112000);
      conductHalfLifeTicks = (long) number(p, "conductHalfLifeTicks", 44800, 5600, 560000);
    } catch (java.io.IOException | IllegalArgumentException | SecurityException ex) {
      com.mojang.logging.LogUtils.getLogger().warn("Cannot load learning policy: " + file, ex);
    }
  }

  private static double number(Properties p, String k, double f, double min, double max) {
    String raw = p.getProperty(k);
    if (raw == null) return f;
    try {
      double v = Double.parseDouble(raw);
      return Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : f;
    } catch (NumberFormatException x) {
      return f;
    }
  }
}
