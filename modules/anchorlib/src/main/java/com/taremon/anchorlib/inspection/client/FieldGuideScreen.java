package com.taremon.anchorlib.inspection.client;

import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Searchable, linked field guide. It only renders server-owned reference documents. */
public final class FieldGuideScreen extends Screen {
  private final Screen parent;
  private final Supplier<JsonArray> catalogue;
  private final Consumer<String> request;
  private final Runnable ping;
  private final List<String> history = new ArrayList<>();
  private int position = -1, scroll, listScroll, maxScroll;
  private String key = "", search = "", tab = "About";
  private final List<GuideRichText.Link> roots = new ArrayList<>();
  private final LinkedTooltips tips = new LinkedTooltips(this::navigate);

  public FieldGuideScreen(
      Screen parent,
      Supplier<JsonArray> catalogue,
      Consumer<String> request,
      Runnable ping,
      String key) {
    super(Component.literal("Taremon · Field guide"));
    this.parent = parent;
    this.catalogue = catalogue;
    this.request = request;
    this.ping = ping;
    navigate(key);
  }

  private int side() {
    return Math.min(184, Math.max(112, width / 3));
  }

  public void navigate(String key) {
    if (key == null) key = "";
    if (position >= 0 && this.key.equals(key)) {
      request.accept(key);
      return;
    }
    while (history.size() > position + 1) history.remove(history.size() - 1);
    history.add(key);
    if (history.size() > 64) history.remove(0);
    position = history.size() - 1;
    select(key);
  }

  private void select(String key) {
    this.key = key;
    scroll = 0;
    tab = "About";
    tips.clear();
    request.accept(key);
    if (minecraft != null) rebuildWidgets();
  }

  private void back(int delta) {
    int n = position + delta;
    if (n >= 0 && n < history.size()) {
      position = n;
      select(history.get(n));
    }
  }

  protected void init() {
    addRenderableWidget(InspectionTheme.button(8, 29, 43, "Back", () -> back(-1))).active =
        position > 0;
    addRenderableWidget(InspectionTheme.button(54, 29, 48, "Next", () -> back(1))).active =
        position + 1 < history.size();
    addRenderableWidget(InspectionTheme.button(105, 29, 44, "Index", () -> navigate("")));
    addRenderableWidget(InspectionTheme.button(width - 65, 29, 57, "Close", this::onClose));
    var box = new EditBox(font, 8, 54, side() - 15, 18, Component.literal("Search guide"));
    box.setHint(Component.literal("Search organisms…"));
    box.setValue(search);
    box.setResponder(
        v -> {
          search = v;
          listScroll = 0;
        });
    addRenderableWidget(box);
    if (!key.isEmpty() && !key.startsWith("term:")) {
      String[] tabs = {"About", "Habitat", "Food web", "Discoveries"};
      int w = (width - side() - 16) / 4;
      for (int i = 0; i < tabs.length; i++) {
        String t = tabs[i];
        addRenderableWidget(
            InspectionTheme.button(
                side() + 8 + i * w,
                54,
                w - 2,
                t,
                () -> {
                  tab = t;
                  scroll = 0;
                  tips.clear();
                  rebuildWidgets();
                },
                () -> tab.equals(t)));
      }
    }
  }

  public void renderBackground(GuiGraphics g, int x, int y, float p) {}

  public void render(GuiGraphics g, int mx, int my, float partial) {
    InspectionTheme.background(g, width, height, "Taremon Shores / Field guide");
    roots.clear();
    int side = side();
    g.fill(side, 51, side + 1, height, 0xff49615c);
    var filtered = new ArrayList<JsonObject>();
    for (var row : catalogue.get()) {
      var o = row.getAsJsonObject();
      if ((text(o, "title") + " " + text(o, "group"))
          .toLowerCase(Locale.ROOT)
          .contains(search.toLowerCase(Locale.ROOT))) filtered.add(o);
    }
    listScroll =
        Math.max(0, Math.min(listScroll, Math.max(0, filtered.size() - (height - 82) / 31)));
    g.enableScissor(6, 77, side - 3, height - 6);
    int sy = 79;
    for (int i = listScroll; i < filtered.size() && sy + 28 < height; i++, sy += 31) {
      var o = filtered.get(i);
      String k = text(o, "key");
      if (k.equals(key)) g.fill(6, sy - 1, side - 4, sy + 29, 0xff2b4a4c);
      int offset = o.has("sprite") ? 30 : 3;
      if (o.has("sprite")) GuideAccess.sprite(g, o.get("sprite").getAsInt(), 7, sy, 28, true);
      g.drawString(
          font,
          font.plainSubstrByWidth(text(o, "title"), side - offset - 12),
          8 + offset,
          sy + 4,
          k.equals(key) ? InspectionTheme.GOLD : InspectionTheme.TEXT,
          false);
      g.drawString(
          font,
          font.plainSubstrByWidth(text(o, "group"), side - offset - 12),
          8 + offset,
          sy + 16,
          InspectionTheme.MUTED,
          false);
      roots.add(GuideRichText.Link.navigation(6, sy, side - 10, 29, k, text(o, "title")));
    }
    g.disableScissor();
    int x = side + 10, w = width - x - 10, y = 82 - scroll;
    g.enableScissor(x, 78, width - 6, height - 6);
    if (key.isEmpty()) {
      y = heading(g, "Life, conditions and connections", x, y, w);
      y =
          paragraph(
              g,
              "Explore organisms and the resources that connect them. Open this guide from the"
                  + " Anchor or an individual's Biology card.",
              x,
              y,
              w);
      y =
          paragraph(
              g,
              "Highlighted words open information windows. Hold the pointer for 2.5 seconds to pin"
                  + " a window, then explore its highlighted links. Escape closes one window at a"
                  + " time.",
              x,
              y,
              w);
      y =
          paragraph(
              g,
              "Phenotypes share their morph's base sprite. Unobserved variants remain black"
                  + " silhouettes. Discoveries belong to you in this world.",
              x,
              y,
              w);
    } else {
      var a = GuideAccess.article.apply(key);
      if (a.entrySet().isEmpty()) y = paragraph(g, "Loading reference…", x, y, w);
      else {
        if (a.has("sprite")) {
          GuideAccess.sprite(g, a.get("sprite").getAsInt(), x, y, 48, true);
          g.drawString(
              font,
              font.plainSubstrByWidth(text(a, "title"), w - 58),
              x + 55,
              y + 17,
              InspectionTheme.GOLD,
              false);
          y += 55;
        } else y = heading(g, text(a, "title"), x, y, w);
        if (tab.equals("About") || key.startsWith("term:")) {
          for (var p : array(a, "paragraphs")) y = paragraph(g, p.getAsString(), x, y, w);
          for (var group : array(a, "groups")) {
            var o = group.getAsJsonObject();
            if (text(o, "title").equals("Life stages")
                || text(o, "title").equals("Guild relatives")) y = group(g, o, x, y, w);
          }
        } else if (tab.equals("Habitat")) {
          y =
              paragraph(
                  g,
                  "Broad [[niche|game reference envelopes]], not laboratory lethal limits. The"
                      + " brighter band marks the preferred interval. [[genetics|Genes]], stage and"
                      + " local resources change individual suitability.",
                  x,
                  y,
                  w);
          if(a.has("habitatNotes")) y=paragraph(g,text(a,"habitatNotes"),x,y,w);
          for (var range : array(a, "ranges")) {
            var r = range.getAsJsonObject();
            y =
                paragraph(
                    g,
                    "[["
                        + text(r, "key")
                        + "|"
                        + text(r, "title")
                        + "]]  "
                        + number(r, "minimum")
                        + " — "
                        + number(r, "maximum")
                        + " "
                        + text(r, "unit"),
                    x,
                    y,
                    w);
            double min = r.get("minimum").getAsDouble(),
                max = r.get("maximum").getAsDouble(),
                span = Math.max(1e-9, max - min);
            g.fill(x, y, x + w, y + 6, 0xff324e50);
            g.fill(
                x + (int) ((r.get("low").getAsDouble() - min) / span * w),
                y,
                x + (int) ((r.get("high").getAsDouble() - min) / span * w),
                y + 6,
                0xff74b6a1);
            y += 12;
            y =
                paragraph(
                    g,
                    "Preferred: "
                        + number(r, "low")
                        + " — "
                        + number(r, "high")
                        + " "
                        + text(r, "unit"),
                    x,
                    y,
                    w);
          }
          y =
              paragraph(
                  g,
                  "[[oxygen|Oxygen]] uses a 0–1 resource scale. These ranges alone do not guarantee"
                      + " food, support, body clearance or a valid route.",
                  x,
                  y,
                  w);
        } else if (tab.equals("Food web")) {
          y =
              paragraph(
                  g,
                  "Possible [[foodweb|food relationships]]. Meals depend on stage, size, access and"
                      + " encounters. Resource links come from the simulation's feeding plans;"
                      + " physical prey links describe conditional targets.",
                  x,
                  y,
                  w);
          if(a.has("foodNotes")) y=paragraph(g,text(a,"foodNotes"),x,y,w);
          for (var group : array(a, "groups")) {
            var o = group.getAsJsonObject();
            if (!text(o, "title").equals("Life stages")
                && !text(o, "title").equals("Guild relatives")) y = group(g, o, x, y, w);
          }
        } else {
          y =
              paragraph(
                  g,
                  "Observed phenotypes · "
                      + (a.has("observed") ? a.get("observed").getAsInt() : 0)
                      + " / "
                      + array(a, "phenotypes").size()
                      + ". Look at a living organism nearby to record its appearance. Opening a"
                      + " reference page does not unlock it.",
                  x,
                  y,
                  w);
          int cw = Math.max(52, Math.min(100, w / 3)), cols = Math.max(1, w / cw), i = 0;
          for (var v : array(a, "phenotypes")) {
            var o = v.getAsJsonObject();
            int px = x + i % cols * cw, py = y + i / cols * 53;
            GuideAccess.discoverySprite(g,o.get("sprite").getAsInt(),o.has("phenotypeSprite")?o.get("phenotypeSprite").getAsInt():-1,px+8,py,32,o.get("known").getAsBoolean());
            g.drawString(
                font,
                font.plainSubstrByWidth(text(o, "label"), cw - 3),
                px,
                py + 35,
                InspectionTheme.MUTED,
                false);
            i++;
          }
          y += ((i + cols - 1) / cols) * 53;
        }
      }
    }
    g.disableScissor();
    maxScroll = Math.max(0, y + scroll - height + 12);
    super.render(g, mx, my, partial);
    tips.render(g, roots, mx, my, width, height);
  }

  private int heading(GuiGraphics g, String text, int x, int y, int width) {
    g.drawString(font, font.plainSubstrByWidth(text, width), x, y, InspectionTheme.GOLD, false);
    return y + 20;
  }

  private int paragraph(GuiGraphics g, String t, int x, int y, int w) {
    return GuideRichText.draw(g, font, t, x, y, w, InspectionTheme.TEXT, roots, 79, height - 6) + 7;
  }

  private int group(GuiGraphics g, JsonObject o, int x, int y, int w) {
    y = heading(g, text(o, "title"), x, y, w);
    for (var v : array(o, "items")) {
      var item = v.getAsJsonObject();
      boolean sprite = item.has("sprite");
      if (sprite) GuideAccess.sprite(g, item.get("sprite").getAsInt(), x, y, 24, true);
      int tx = x + (sprite ? 29 : 0);
      if (y >= 79 && y + 24 < height - 6) {
        String label=font.plainSubstrByWidth(text(item,"title"),Math.max(1,w-(tx-x)));
        int length=font.width(label);
        g.drawString(font,label,tx,y+7,InspectionTheme.GOLD,false);
        g.fill(tx,y+16,tx+length,y+17,0xff7fbaa9);
        roots.add(new GuideRichText.Link(tx,y+7,length,11,text(item,"key"),label));
        if(sprite) roots.add(GuideRichText.Link.navigation(x,y,24,24,text(item,"key"),label));
      }
      y += 27;
    }
    return y + 6;
  }

  public boolean mouseClicked(double x, double y, int button) {
    if (button == 0) {
      if (tips.click(x, y)) return true;
      for (var link : roots)
        if (link.contains(x, y)) {
          navigate(link.key());
          return true;
        }
    }
    return super.mouseClicked(x, y, button);
  }

  public boolean mouseScrolled(double x, double y, double dx, double dy) {
    tips.clear();
    if (x < side()) listScroll = Math.max(0, listScroll - (int) (dy * 2));
    else scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (dy * 20)));
    return true;
  }

  public boolean keyPressed(int key, int scan, int mods) {
    if (key == 256 && tips.pop()) return true;
    return super.keyPressed(key, scan, mods);
  }

  public void tick() {
    if (minecraft.level != null && minecraft.level.getGameTime() % 40 == 0) ping.run();
  }

  public boolean isPauseScreen() {
    return false;
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  private static String text(JsonObject o, String k) {
    return o.has(k) ? o.get(k).getAsString() : "";
  }

  private static JsonArray array(JsonObject o, String k) {
    return o.has(k) ? o.getAsJsonArray(k) : new JsonArray();
  }

  private static String number(JsonObject o, String k) {
    return String.format(Locale.ROOT, "%.1f", o.get(k).getAsDouble());
  }
}
