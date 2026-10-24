package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.OverlayView;
import java.util.*;
import java.nio.file.*;

/** Client-only presentation preferences. No server configuration or simulation setting is modified. */
public final class OverlayClientOptions {
  private static OverlayView view = OverlayView.DEFAULT;
  private static boolean loaded;
  public static boolean showStats;

  private static Path file() {
    return net.neoforged.fml.loading.FMLPaths.CONFIGDIR
        .get()
        .resolve("anchorlib-overlay-client.properties");
  }

  public static OverlayView view() {
    if (!loaded) {
      loaded = true;
      try {
        var p = new Properties();
        if (Files.exists(file()))
          try (var in = Files.newInputStream(file())) {
            p.load(in);
          }
        view =
            new OverlayView(
                Integer.parseInt(p.getProperty("viewDistance", "24")),
                Boolean.parseBoolean(p.getProperty("boundaries", "true")),
                Boolean.parseBoolean(p.getProperty("xray", "true")),
                Boolean.parseBoolean(p.getProperty("arrowLod", "true")));
        showStats = Boolean.parseBoolean(p.getProperty("showStats", "false"));
        save();
      } catch (Exception e) {
        com.mojang.logging.LogUtils.getLogger()
            .warn("Invalid overlay client options; bounded defaults retained", e);
      }
    }
    return view;
  }

  public static void set(OverlayView next) {
    view = next;
    loaded = true;
    save();
  }

  public static void stats() {
    showStats = !showStats;
    save();
  }

  private static void save() {
    try {
      Files.createDirectories(file().getParent());
      var p = new Properties();
      p.setProperty("viewDistance", Integer.toString(view.radius()));
      p.setProperty("boundaries", Boolean.toString(view.boundaries()));
      p.setProperty("xray", Boolean.toString(view.xray()));
      p.setProperty("arrowLod", Boolean.toString(view.arrowLod()));
      p.setProperty("showStats", Boolean.toString(showStats));
      try (var out = Files.newOutputStream(file())) {
        p.store(
            out,
            "Client overlay presentation only. 0=whole Anchor. Physical cells, AI and simulation cadence are unchanged.");
      }
    } catch (Exception e) {
      com.mojang.logging.LogUtils.getLogger().warn("Could not save overlay client options", e);
    }
  }

  private OverlayClientOptions() {}
}
