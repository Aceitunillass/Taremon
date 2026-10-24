package com.taremon.anchorlib.environment;

import java.nio.file.*;
import java.util.Properties;

public final class GridWorkConfig {
  private GridWorkConfig() {}

  private static boolean loaded;
  public static AnchorGeometry newGeometry = AnchorGeometry.CUBE_75;
  public static int biologyScans = 20,
      biologyUpdates = 160,
      environmentScans = 48,
      environmentUpdates = 160,
      environmentDebugScans = 128;

  public static synchronized void load(Path file) {
    if (loaded) return;
    loaded = true;
    try {
      var p = new Properties();
      boolean write = !Files.exists(file);
      if (!write) {
        try (var in = Files.newInputStream(file)) {
          p.load(in);
        }
      } else {
        p.setProperty("newAnchorShape", "CUBE");
        p.setProperty("newAnchorHalfExtentCells", "12");
        p.setProperty("biologyScans", "20");
        p.setProperty("biologyUpdates", "160");
        p.setProperty("environmentScans", "48");
        p.setProperty("environmentUpdates", "160");
        p.setProperty("environmentDebugScans", "128");
      }
      // Adopt the previous generated default once; preserve other sizes and every work budget.
      if (!p.containsKey("newAnchorDefaultVersion")) {
        if ("CUBE".equals(p.getProperty("newAnchorShape", "CUBE"))
            && "15".equals(p.getProperty("newAnchorHalfExtentCells")))
          p.setProperty("newAnchorHalfExtentCells", "12");
        p.setProperty("newAnchorDefaultVersion", "75");
        write = true;
      }
      var shape = AnchorShape.valueOf(p.getProperty("newAnchorShape", "CUBE"));
      newGeometry =
          shape == AnchorShape.LEGACY_CYLINDER
              ? AnchorGeometry.LEGACY
              : new AnchorGeometry(shape, 3, number(p, "newAnchorHalfExtentCells", 12, 0, 15));
      biologyScans = number(p, "biologyScans", 20, 1, 256);
      biologyUpdates = number(p, "biologyUpdates", 160, 1, 1024);
      environmentScans = number(p, "environmentScans", 48, 1, 256);
      environmentUpdates = number(p, "environmentUpdates", 160, 1, 1024);
      environmentDebugScans = number(p, "environmentDebugScans", 128, 1, 256);
      if (write) {
        Files.createDirectories(file.toAbsolutePath().getParent());
        try (var out = Files.newOutputStream(file)) {
          p.store(
              out,
              "New Anchor default: cube 75. Saved Anchor geometry and world-tick work budgets are unchanged.");
        }
      }
    } catch (java.io.IOException | IllegalArgumentException | SecurityException ex) {
      com.mojang.logging.LogUtils.getLogger()
          .warn("Invalid Anchor grid configuration; bounded defaults retained", ex);
    }
  }

  private static int number(Properties p, String k, int fallback, int min, int max) {
    String raw = p.getProperty(k);
    if (raw == null) return fallback;
    try {
      return Math.max(min, Math.min(max, Integer.parseInt(raw)));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }

  public static int biologyScans(AnchorGeometry g) {
    return g.shape() == AnchorShape.LEGACY_CYLINDER ? 8 : biologyScans;
  }

  public static int biologyUpdates(AnchorGeometry g) {
    return g.shape() == AnchorShape.LEGACY_CYLINDER ? 64 : biologyUpdates;
  }

  public static int environmentScans(AnchorGeometry g) {
    return g.shape() == AnchorShape.LEGACY_CYLINDER ? 32 : environmentScans;
  }

  public static int environmentUpdates(AnchorGeometry g) {
    return g.shape() == AnchorShape.LEGACY_CYLINDER ? 112 : environmentUpdates;
  }
}
