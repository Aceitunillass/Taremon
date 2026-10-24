package com.taremon.shores.client;

import com.google.gson.*;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BiomassInspectorScreen extends Screen {
  private static JsonArray entries = new JsonArray();
  private static int page;
  private static boolean next;
  private String selected = "";
  private int scroll;

  public BiomassInspectorScreen() {
    super(Component.literal("Biomass Inspector"));
  }

  public static void receive(JsonObject data) {
    entries = data.getAsJsonArray("individuals");
    page = data.has("page") ? data.get("page").getAsInt() : 0;
    next = data.has("hasNext") && data.get("hasNext").getAsBoolean();
    var mc = Minecraft.getInstance();
    if (data.has("open") && data.get("open").getAsBoolean())
      mc.setScreen(new BiomassInspectorScreen());
    else if (mc.screen instanceof BiomassInspectorScreen s) s.rebuildWidgets();
  }

  private static void turn(int delta) {
    if (delta > 0 && !next) return;
    var q = new JsonObject();
    q.addProperty("action", "biomass_page");
    q.addProperty("value", Math.max(0, page + delta));
    PacketDistributor.sendToServer(new InspectorNetwork.Request(q.toString()));
  }

  @Override
  protected void init() {
    addRenderableWidget(
        com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                Component.literal("Page <"), b -> turn(-1))
            .bounds(8, height - 26, 60, 20)
            .build());
    addRenderableWidget(
        com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                Component.literal("Page >"), b -> turn(1))
            .bounds(72, height - 26, 60, 20)
            .build());
    boolean found = false;
    for (var e : entries)
      if (e.getAsJsonObject().get("uuid").getAsString().equals(selected)) found = true;
    if (!found) selected = "";
    int y = 36;
    for (var e : entries) {
      var o = e.getAsJsonObject();
      String id = o.get("uuid").getAsString();
      if (selected.isEmpty()) selected = id;
      addRenderableWidget(
          com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                  Component.literal(font.plainSubstrByWidth(o.get("name").getAsString(), 145)),
                  b -> {
                    selected = id;
                    scroll = 0;
                  })
              .bounds(8, y, 155, 20)
              .build());
      y += 23;
    }
    addRenderableWidget(
        com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                Component.literal("Open detailed sheet"),
                b -> {
                  var request = new JsonObject();
                  request.addProperty("action", "open_biology_sheet");
                  request.addProperty("selected", selected);
                  PacketDistributor.sendToServer(new InspectorNetwork.Request(request.toString()));
                })
            .bounds(175, height - 26, 140, 20)
            .build());
    addRenderableWidget(
        com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                Component.literal("Close"), b -> onClose())
            .bounds(width - 72, height - 26, 64, 20)
            .build());
  }

  @Override
  public void renderBackground(GuiGraphics g, int x, int y, float partial) {}

  @Override
  public void render(GuiGraphics g, int mx, int my, float partial) {
    g.fill(0, 0, width, height, 0xee15262e);
    g.drawString(
        font, "Biomass Inspector | living populations & colonies", 8, 12, 0xfff5dbab, false);
    int y = 38 - scroll;
    g.enableScissor(173, 34, width - 8, height - 30);
    for (var e : entries) {
      var o = e.getAsJsonObject();
      if (!o.get("uuid").getAsString().equals(selected)) continue;
      for (String stat : new String[] {"progress", "hunger", "health", "energy", "happiness"}) {
        if (!o.has(stat)) continue;
        double value = o.get(stat).getAsDouble();
        int w = Math.max(30, width - 190);
        g.drawString(
            font,
            (stat.equals("progress") ? "Biomass progress" : stat)
                + ": "
                + String.format(java.util.Locale.ROOT, "%.3f", value),
            175,
            y,
            0xffd9e7e4,
            false);
        g.fill(175, y + 11, 175 + w, y + 15, 0xff34464e);
        g.fill(
            175,
            y + 11,
            175 + (int) (w * Math.max(0, Math.min(1, value))),
            y + 15,
            stat.equals("hunger") ? 0xffdfad68 : 0xff79c9a4);
        y += 22;
      }
      y += 8;
      for (var field : o.entrySet()) {
        if (java.util.Set.of(
                    "uuid",
                    "progress",
                    "hunger",
                    "health",
                    "energy",
                    "happiness",
                    "biomass",
                    "cell",
                    "reproductionProgress")
                .contains(field.getKey())
            || !field.getValue().isJsonPrimitive()) continue;
        String text =
            field.getKey()
                + ": "
                + (field.getValue().getAsJsonPrimitive().isNumber()
                    ? new java.math.BigDecimal(field.getValue().getAsString())
                        .setScale(9, java.math.RoundingMode.HALF_UP)
                        .stripTrailingZeros()
                        .toPlainString()
                    : field.getValue().getAsString());
        for (var line : font.split(Component.literal(text), Math.max(40, width - 190))) {
          g.drawString(font, line, 175, y, 0xffd9e7e4, false);
          y += 11;
        }
        y += 4;
      }
    }
    g.disableScissor();
    super.render(g, mx, my, partial);
  }

  @Override
  public boolean mouseScrolled(double x, double y, double dx, double dy) {
    scroll = Math.max(0, scroll + (dy < 0 ? 22 : -22));
    return true;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void onClose() {
    PacketDistributor.sendToServer(new InspectorNetwork.Request("{\"action\":\"biomass_close\"}"));
    super.onClose();
  }
}
