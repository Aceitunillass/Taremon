package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.*;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class OverlayUi {
  private OverlayUi() {}

  public static Component component(OverlayText text) {
    return Component.translatableWithFallback(text.key(), text.fallback());
  }

  public static String text(OverlayText text) {
    return component(text).getString();
  }

  public static void hud(OverlayClientBinding binding, GuiGraphics g, Minecraft mc) {
    var cache = binding.cache();
    if (!cache.selection().active() || !binding.visible(mc) || binding.inspectorOpen(mc)) return;
    var metric = cache.registry().metric(cache.selection().metric());
    if (metric == null) return;
    if (OverlayClientOptions.showStats) {
      var s = binding.renderer().stats;
      int row = mc.getWindow().getGuiScaledHeight() - 50;
      g.fill(4, row - 4, 310, row + 44, 0x99000000);
      g.drawString(
          mc.font,
          OverlayClientOptions.view().rangeLabel()
              + " — "
              + s.faces
              + " faces / "
              + s.drawCalls
              + " draws",
          8,
          row,
          0xffffffff,
          false);
      g.drawString(
          mc.font,
          String.format(
              java.util.Locale.ROOT,
              "Overlay CPU %.2f ms; sort %.2f; build %.2f",
              s.cpuMs,
              s.sortMs,
              s.buildMs),
          8,
          row + 12,
          0xffdddddd,
          false);
      g.drawString(
          mc.font,
          "Rebuilds "
              + s.rebuilds
              + " / index uploads "
              + s.indexUploads
              + (s.recording() ? " — recording" : ""),
          8,
          row + 24,
          0xffdddddd,
          false);
    }
    String title = text(metric.label()) + " — " + binding.label();
    int x = 8, y = 8, barW = 96, panelW = Math.max(barW + 8, mc.font.width(title) + 8);
    if (metric instanceof ScalarMetric<?> scalar) {
      g.fill(x - 4, y - 4, x + panelW, y + 48, 0x99000000);
      g.drawString(mc.font, title, x, y, 0xffffffff, true);
      for (int i = 0; i < 24; i++)
        g.fill(x + i * 4, y + 13, x + (i + 1) * 4, y + 18, scalar.gradient().color(i / 23.0));
      g.drawString(
          mc.font,
          text(scalar.lowLabel()) + " " + scalar.format(scalar.minimum()),
          x,
          y + 22,
          0xffdddddd,
          false);
      String right = scalar.format(scalar.maximum()) + " " + text(scalar.highLabel());
      g.drawString(mc.font, right, x + barW - mc.font.width(right), y + 22, 0xffdddddd, false);
      int size = cache.geometry() == null ? 3 : cache.geometry().cellSize();
      g.drawString(
          mc.font,
          size + "x" + size + "x" + size + " volume — loaded " + cache.loadedPercent() + "%",
          x,
          y + 35,
          0xffdddddd,
          false);
    } else if (metric instanceof VectorMetric<?> vector) {
      panelW = Math.max(panelW, 225);
      g.fill(x - 4, y - 4, x + panelW, y + 60, 0x99000000);
      g.drawString(mc.font, title, x, y, 0xffffffff, true);
      for (int i = 0; i < 24; i++)
        g.fill(x + i * 4, y + 13, x + (i + 1) * 4, y + 18, vector.gradient().color(i / 23.0));
      g.drawString(
          mc.font, "Color = Temperature (contrast enhanced)", x, y + 23, 0xffdddddd, false);
      g.drawString(
          mc.font, "Gaps = strength; dot = still; air + water", x, y + 35, 0xffdddddd, false);
      g.drawString(mc.font, "loaded " + cache.loadedPercent() + "%", x, y + 47, 0xffdddddd, false);
    } else if (metric instanceof CategoricalMetric<?> category) {
      for (var c : category.categories())
        panelW = Math.max(panelW, mc.font.width(text(c.label())) + 26);
      int h = 25 + category.categories().size() * 12;
      g.fill(x - 4, y - 4, x + panelW, y + h + 12, 0x99000000);
      g.drawString(mc.font, title, x, y, 0xffffffff, true);
      int row = y + 14;
      for (var c : category.categories()) {
        g.fill(x, row, x + 8, row + 8, 0xff000000 | c.rgb());
        g.drawString(
            mc.font,
            text(c.label()) + (c.id().equals(cache.selection().filter()) ? " ON" : ""),
            x + 12,
            row,
            c.id().equals(cache.selection().filter()) ? 0xffffffff : 0xffaaaaaa,
            false);
        row += 12;
      }
      g.drawString(
          mc.font, "blocks — loaded " + cache.loadedPercent() + "%", x, row + 2, 0xffdddddd, false);
    }
  }
}
