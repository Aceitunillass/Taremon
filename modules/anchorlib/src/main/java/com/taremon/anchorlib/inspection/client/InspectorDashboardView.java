package com.taremon.anchorlib.inspection.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Cached chart data and static ring geometry. No world queries, AWT, uploads or simulation work. */
public final class InspectorDashboardView {
  private static final int INK = 0xffe4efed,
      MUTED = 0xffa3bebc,
      GOLD = 0xffe8c991,
      PANEL = 0xff142e35;
  private static final int[] COLORS = {
    0xff79cbb3,
    0xffe3bd79,
    0xff8aaed7,
    0xffdf958b,
    0xffb6a5d8,
    0xff7bc8d3,
    0xffc3cc86,
    0xffd2a57f,
    0xffa0b8c2
  };
  private static final int N = 96;
  private static final float[] X = new float[N + 1], Y = new float[N + 1];

  static {
    for (int i = 0; i <= N; i++) {
      double angle = i * Math.PI * 2 / N - Math.PI / 2;
      X[i] = (float) Math.cos(angle);
      Y[i] = (float) Math.sin(angle);
    }
  }

  private record Slice(String label, int count, String filter, int color) {}

  private record Chart(String title, List<Slice> slices, int total) {}

  private record Hit(int x, int y, int w, int h, Slice slice, int total) {}

  private record Ring(int x, int y, int r, Chart chart) {}

  private JsonObject last;
  private final Set<String> ratios = new HashSet<>();
  private final List<Chart> charts = new ArrayList<>();
  private final List<Hit> hits = new ArrayList<>();
  private final List<Ring> rings = new ArrayList<>();
  private String tooltip = "";
  private int contentHeight;

  private void update(JsonObject data) {
    if (last == data) return;
    last = data;
    ratios.clear();
    charts.clear();
    if (data.has("scoreFields"))
      for (var v : data.getAsJsonArray("scoreFields")) ratios.add(v.getAsString());
    if (!data.has("dashboard")) return;
    for (var item : data.getAsJsonObject("dashboard").getAsJsonArray("charts")) {
      var row = item.getAsJsonObject();
      var slices = new ArrayList<Slice>();
      int total = 0;
      for (var x : row.getAsJsonArray("slices")) {
        var s = x.getAsJsonObject();
        int count = Math.max(0, s.get("count").getAsInt());
        String filter = s.get("filter").getAsString();
        slices.add(
            new Slice(
                s.get("label").getAsString(),
                count,
                filter,
                COLORS[Math.floorMod(filter.hashCode(), COLORS.length)]));
        total += count;
      }
      charts.add(new Chart(row.get("title").getAsString(), List.copyOf(slices), total));
    }
  }

  private static void text(GuiGraphics g, Font f, String s, int x, int y, int color, int w) {
    g.drawString(f, f.plainSubstrByWidth(s, Math.max(0, w)), x, y, color, false);
  }

  private static void panel(GuiGraphics g, int x, int y, int w, int h) {
    g.fill(x, y, x + w, y + h, PANEL);
    g.fill(x, y, x + w, y + 1, 0xff365458);
    g.fill(x, y, x + 2, y + h, 0xff477b79);
  }

  private static void tile(GuiGraphics g, Font f, String name, String value, int x, int y, int w) {
    panel(g, x, y, w, 37);
    text(g, f, name, x + 9, y + 6, MUTED, w - 18);
    text(g, f, value, x + 9, y + 21, GOLD, w - 18);
  }

  public int maximumOffset(int height, int bottom) {
    return Math.max(0, (contentHeight - (height - bottom - 76) + 19) / 20);
  }

  public String click(double x, double y) {
    for (var h : hits)
      if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) return h.slice.filter;
    for (var ring : rings) {
      var s = at(ring, x, y);
      if (s != null) return s.filter;
    }
    return "";
  }

  private static Slice at(Ring r, double x, double y) {
    double dx = x - r.x, dy = y - r.y, d = dx * dx + dy * dy;
    if (d < r.r * r.r * .46 || d > r.r * r.r || r.chart.total == 0) return null;
    double pos = (Math.atan2(dy, dx) + Math.PI / 2 + Math.PI * 2) % (Math.PI * 2) / (Math.PI * 2),
        sum = 0;
    for (var s : r.chart.slices) {
      sum += (double) s.count / r.chart.total;
      if (pos < sum) return s;
    }
    return null;
  }

  private static String caption(Slice s, int total) {
    return s.label
        + " · "
        + s.count
        + " / "
        + total
        + String.format(Locale.ROOT, " (%.1f%%)", total == 0 ? 0 : 100. * s.count / total)
        + " · Click to inspect";
  }

  public void render(
      GuiGraphics g,
      Font f,
      JsonObject data,
      int width,
      int height,
      int offset,
      int mx,
      int my,
      boolean bars,
      boolean individual) {
    update(data);
    hits.clear();
    rings.clear();
    tooltip = "";
    int bottom = individual ? 48 : 73, top = 76 - offset * 20, start = top;
    g.enableScissor(8, 76, width - 8, height - bottom);
    if (data.has("observatory")) {
      var o = data.getAsJsonObject("observatory");
      panel(g, 8, top, width - 16, 55);
      boolean night = o.get("phase").getAsString().equals("Night");
      int color = night ? 0xffacb9e2 : 0xffedca7f;
      g.fill(20, top + 13, 33, top + 26, color);
      if (night) g.fill(25, top + 10, 35, top + 21, PANEL);
      else {
        g.fill(25, top + 8, 28, top + 11, color);
        g.fill(25, top + 28, 28, top + 31, color);
        g.fill(15, top + 18, 18, top + 21, color);
        g.fill(35, top + 18, 38, top + 21, color);
      }
      text(
          g,
          f,
          o.get("time").getAsString() + " / " + o.get("phase").getAsString(),
          48,
          top + 9,
          GOLD,
          width - 66);
      text(
          g,
          f,
          o.get("season").getAsString() + " · " + o.get("date").getAsString(),
          48,
          top + 24,
          MUTED,
          width - 66);
      g.fill(48, top + 41, width - 20, top + 44, 0xff304b52);
      g.fill(
          48,
          top + 41,
          48 + (int) ((width - 68) * o.get("progress").getAsDouble()),
          top + 44,
          color);
      top += 64;
    }
    int end = top;
    if (!individual && data.has("dashboard")) {
      var d = data.getAsJsonObject("dashboard");
      int tw = (width - 32) / 3;
      tile(g, f, "Observed organisms", d.get("observed").getAsString(), 8, top, tw);
      tile(g, f, "Cell populations", d.get("cellPopulations").getAsString(), 16 + tw, top, tw);
      tile(g, f, "Not currently observed", d.get("unobserved").getAsString(), 24 + tw * 2, top, tw);
      int cols = width >= 600 ? 3 : width >= 420 ? 2 : 1, cw = (width - 16 - (cols - 1) * 8) / cols;
      for (int i = 0; i < charts.size(); i++)
        chart(
            g,
            f,
            charts.get(i),
            8 + (i % cols) * (cw + 8),
            top + 47 + (i / cols) * 181,
            cw,
            mx,
            my,
            bars,
            bottom,
            height);
      end = top + 47 + ((charts.size() + cols - 1) / cols) * 181;
      text(g, f, "LOCAL OBSERVATORY / select a category to browse", 10, end, GOLD, width - 20);
      text(
          g,
          f,
          "Individuals and colonies; cell populations are counted separately.",
          10,
          end + 14,
          MUTED,
          width - 20);
      end += 35;
    }
    if (data.has("fields"))
      end =
          fields(g, f, data.getAsJsonObject("fields"), 8, end, width - 16, mx, my, height - bottom);
    else text(g, f, "Waiting for a local observation…", 12, end + 12, MUTED, width - 24);
    contentHeight = end - start + 8;
    g.disableScissor();
    if (!tooltip.isEmpty()) g.renderTooltip(f, Component.literal(tooltip), mx, my);
  }

  private int fields(
      GuiGraphics g, Font f, JsonObject fields, int x, int y, int w, int mx, int my, int bottom) {
    int cols = w >= 500 ? 3 : w >= 320 ? 2 : 1, cw = (w - (cols - 1) * 7) / cols, i = 0;
    for (var e : fields.entrySet()) {
      var v = e.getValue();
      if (!v.isJsonPrimitive()) continue;
      int bx = x + (i % cols) * (cw + 7), by = y + (i / cols) * 47;
      i++;
      if (by + 40 < 76 || by >= bottom) continue;
      panel(g, bx, by, cw, 40);
      String key = e.getKey();
      text(g, f, key, bx + 8, by + 6, MUTED, cw - 16);
      String value = com.taremon.anchorlib.inspection.workspace.InspectorFieldFormat.value(key, v);
      if (ratios.contains(key) && v.getAsJsonPrimitive().isNumber()) {
        double n = Math.max(0, Math.min(1, v.getAsDouble()));
        int bw = Math.max(10, cw - 62),
            color =
                key.equals("Hunger")
                        || key.equals("Thirst")
                        || key.equals("Threat")
                        || key.toLowerCase(Locale.ROOT).contains("stress")
                    ? 0xffe0a08a
                    : 0xff84cdb7;
        g.fill(bx + 8, by + 25, bx + 8 + bw, by + 30, 0xff2b454b);
        g.fill(bx + 8, by + 25, bx + 8 + (int) Math.round(bw * n), by + 30, color);
        text(g, f, value, bx + cw - 45, by + 22, INK, 39);
      } else text(g, f, value, bx + 8, by + 23, INK, cw - 16);
      if (mx >= bx && mx < bx + cw && my >= Math.max(76, by) && my < Math.min(bottom, by + 40))
        tooltip =
            key
                + ": "
                + value
                + (key.endsWith(" availability")
                    ? " · Relative abundance on the resource scale; not a population cap."
                    : "");
    }
    return y + ((i + cols - 1) / cols) * 47;
  }

  private void hit(int x, int y, int w, int h, Slice s, int total, int mx, int my, int bottom) {
    if (y < 76 || y + h > bottom) return;
    hits.add(new Hit(x, y, w, h, s, total));
    if (mx >= x && mx < x + w && my >= y && my < y + h) tooltip = caption(s, total);
  }

  private void chart(
      GuiGraphics g,
      Font f,
      Chart c,
      int x,
      int y,
      int w,
      int mx,
      int my,
      boolean bars,
      int bottom,
      int height) {
    if (y + 173 < 76 || y >= height - bottom) return;
    panel(g, x, y, w, 173);
    text(g, f, c.title, x + 9, y + 9, GOLD, w - 18);
    if (!bars) {
      var region = new Ring(x + w / 2, y + 58, 27, c);
      rings.add(region);
      ring(g, region);
      g.drawCenteredString(f, Integer.toString(c.total), region.x, region.y - 3, INK);
      if (my >= 76 && my < height - bottom) {
        var hover = at(region, mx, my);
        if (hover != null) tooltip = caption(hover, c.total);
      }
      text(g, f, "observations", x + 8, y + 88, MUTED, w - 16);
    } else {
      double sum = 0;
      int at = x + 10;
      for (var s : c.slices) {
        sum += c.total == 0 ? 0 : (double) s.count / c.total;
        int end = x + 10 + (int) Math.round((w - 20) * sum);
        g.fill(at, y + 40, end, y + 66, s.color);
        if (end > at) hit(at, y + 40, end - at, 26, s, c.total, mx, my, height - bottom);
        at = end;
      }
      text(g, f, c.total + " observations", x + 10, y + 77, INK, w - 20);
    }
    for (int i = 0; i < Math.min(4, c.slices.size()); i++) {
      var s = c.slices.get(i);
      int ly = y + 103 + i * 14;
      g.fill(x + 10, ly + 2, x + 15, ly + 7, s.color);
      text(g, f, s.label, x + 21, ly, INK, w - 68);
      text(
          g,
          f,
          c.total == 0 ? "0%" : String.format(Locale.ROOT, "%.0f%%", 100. * s.count / c.total),
          x + w - 40,
          ly,
          MUTED,
          34);
      hit(x + 7, ly - 1, w - 14, 13, s, c.total, mx, my, height - bottom);
    }
    if (c.slices.size() > 4)
      text(
          g, f, "+" + (c.slices.size() - 4) + " more · hover chart", x + 9, y + 161, MUTED, w - 18);
    if (c.total == 0) text(g, f, "No observations yet", x + 8, y + 111, MUTED, w - 16);
  }

  private static void ring(GuiGraphics g, Ring ring) {
    g.flush();
    RenderSystem.setShader(GameRenderer::getPositionColorShader);
    RenderSystem.enableBlend();
    RenderSystem.disableCull();
    var b =
        Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    var m = g.pose().last().pose();
    var c = ring.chart;
    int j = 0;
    double end = c.slices.isEmpty() ? 1 : (double) c.slices.getFirst().count / Math.max(1, c.total);
    for (int i = 0; i < N; i++) {
      while ((i + .5) / N >= end && j < c.slices.size() - 1) {
        j++;
        end += (double) c.slices.get(j).count / Math.max(1, c.total);
      }
      int color = c.total == 0 ? 0xff365458 : c.slices.get(j).color;
      float x = ring.x, y = ring.y, r = ring.r;
      b.addVertex(m, x + X[i] * r, y + Y[i] * r, 0).setColor(color);
      b.addVertex(m, x + X[i] * r * .68f, y + Y[i] * r * .68f, 0).setColor(color);
      b.addVertex(m, x + X[i + 1] * r * .68f, y + Y[i + 1] * r * .68f, 0).setColor(color);
      b.addVertex(m, x + X[i + 1] * r, y + Y[i + 1] * r, 0).setColor(color);
    }
    BufferUploader.drawWithShader(b.buildOrThrow());
    RenderSystem.enableCull();
  }
}
