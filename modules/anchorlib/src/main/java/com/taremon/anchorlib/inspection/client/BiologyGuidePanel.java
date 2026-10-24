package com.taremon.anchorlib.inspection.client;

import com.google.gson.*;
import com.taremon.anchorlib.inspection.workspace.PlayerObservationText;
import java.util.*;
import net.minecraft.client.gui.*;

/** Compact ecological links beside an individual's original biological measurements. */
public final class BiologyGuidePanel {
  private int maximumOffset;
  public int maximumOffset(){return maximumOffset;}
  private final List<GuideRichText.Link> roots = new ArrayList<>();
  private final LinkedTooltips tips = new LinkedTooltips(k -> GuideAccess.open.accept(k));

  public void render(GuiGraphics g, Font f, JsonObject data, int width, int height, int scroll) {
    roots.clear();
    var guide = data.getAsJsonObject("guideSummary");
    int x = 10, y = 78 - scroll * 12, w = width - 20;
    g.enableScissor(8, 76, width - 8, height - 48);
    if (guide.has("sprite")) GuideAccess.sprite(g, guide.get("sprite").getAsInt(), x, y, 32, true);
    String key = guide.get("key").getAsString(), title = guide.get("title").getAsString();
    g.drawString(f, title + " · Field guide", x + 38, y + 10, InspectionTheme.GOLD, false);
    link(x, y, w, 34, key, title, height);
    y += 40;
    y =
        GuideRichText.draw(
                g,
                f,
                "[[suitability|Reference habitat]] · [[genetics|individual genes]] and"
                    + " [[oxygen|oxygen]] also matter.",
                x,
                y,
                w,
                InspectionTheme.TEXT,
                roots,
                76,
                height - 48)
            + 6;
    for (var value : guide.getAsJsonArray("ranges")) {
      var r = value.getAsJsonObject();
      String text =
          "[["
              + r.get("key").getAsString()
              + "|"
              + r.get("title").getAsString()
              + "]]  "
              + r.get("minimum").getAsString()
              + "–"
              + r.get("maximum").getAsString()
              + " "
              + r.get("unit").getAsString()
              + "  (preferred "
              + r.get("low").getAsString()
              + "–"
              + r.get("high").getAsString()
              + ")";
      y = GuideRichText.draw(g, f, text, x, y, w, InspectionTheme.TEXT, roots, 76, height - 48) + 3;
    }
    for (var group : guide.getAsJsonArray("groups")) {
      var o = group.getAsJsonObject();
      String label = o.get("title").getAsString();
      if (!label.equals("Eats / uses") && !label.equals("Potential predators")) continue;
      g.drawString(f, label, x, y, InspectionTheme.GOLD, false);
      y += 14;
      int px = x;
      for (var item : o.getAsJsonArray("items")) {
        var a = item.getAsJsonObject();
        int itemWidth =
            a.has("sprite") ? 31 : Math.min(w, f.width(a.get("title").getAsString()) + 9);
        if (px + itemWidth > x + w) {
          px = x;
          y += 32;
        }
        if (a.has("sprite")) GuideAccess.sprite(g, a.get("sprite").getAsInt(), px, y, 28, true);
        else g.drawString(f, a.get("title").getAsString(), px, y + 9, InspectionTheme.TEXT, false);
        link(
            px, y, itemWidth, 29, a.get("key").getAsString(), a.get("title").getAsString(), height);
        px += itemWidth;
      }
      y += 36;
    }
    y =
        GuideRichText.draw(
                g,
                f,
                "[[foodweb|Possible links]] depend on stage, size and access; they are not"
                    + " guaranteed meals.",
                x,
                y,
                w,
                InspectionTheme.MUTED,
                roots,
                76,
                height - 48)
            + 10;
    if(data.has("fields")) for(var field:data.getAsJsonObject("fields").entrySet()) {
      if(!PlayerObservationText.visibleBiology(field.getKey(),field.getValue())) continue;
      String label=java.util.Set.of("Age","Born","Reached adulthood").contains(field.getKey())?"[[simulation_time|"+field.getKey()+"]]":field.getKey();
      String text=label+": "+com.taremon.anchorlib.inspection.workspace.InspectorFieldFormat.value(field.getKey(),field.getValue());
      y=GuideRichText.draw(g,f,text,x,y,w,InspectionTheme.TEXT,roots,76,height-48)+3;
    }
    maximumOffset=Math.max(0,(int)Math.ceil((y+scroll*12-(height-48))/12.0));
    g.disableScissor();
  }

  private void link(int x, int y, int w, int h, String key, String title, int height) {
    if (y >= 76 && y + h <= height - 48) roots.add(GuideRichText.Link.navigation(x, y, w, h, key, title));
  }

  public void tooltips(GuiGraphics g, int x, int y, int width, int height) {
    tips.render(g, roots, x, y, width, height);
  }

  public boolean click(double x, double y) {
    if (tips.click(x, y)) return true;
    for (var link : roots)
      if (link.contains(x, y)) {
        GuideAccess.open.accept(link.key());
        return true;
      }
    return false;
  }

  public boolean pop() {
    return tips.pop();
  }

  public void clear() {
    tips.clear();
  }
}
