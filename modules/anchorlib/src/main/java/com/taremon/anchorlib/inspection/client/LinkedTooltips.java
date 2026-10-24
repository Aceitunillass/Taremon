package com.taremon.anchorlib.inspection.client;

import com.google.gson.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Pinned parents remain while the pointer explores a descendant. Escape pops one level. */
public final class LinkedTooltips {
  public final TooltipChain chain = new TooltipChain();
  private final List<GuideRichText.Link> popupLinks = new ArrayList<>();
  private final Consumer<String> open;

  public LinkedTooltips(Consumer<String> open) {
    this.open = open;
  }

  public void render(GuiGraphics g, List<GuideRichText.Link> roots, int mx, int my, int w, int h) {
    long now = System.nanoTime() / 1000000;
    chain.tick(mx, my, now);
    boolean inCard = chain.cards().stream().anyMatch(c -> c.rect.contains(mx, my));
    if (!inCard) GuideRichText.hoveredLink(roots,mx,my).ifPresent(l -> chain.hover(0,l.key(),l.rect(),w,h,now));
    popupLinks.clear();
    var font = Minecraft.getInstance().font;
    for (int depth = 0; depth < chain.cards().size(); depth++) {
      var c = chain.cards().get(depth);
      var article = GuideAccess.article.apply(c.key);
      var paragraphs = new ArrayList<String>();
      if (article.has("paragraphs")) for(var p: article.getAsJsonArray("paragraphs")) {
        paragraphs.add(p.getAsString());
        if(paragraphs.size()==2) break;
      }
      int desiredWidth=140;
      for(String text:paragraphs) desiredWidth=Math.max(desiredWidth,Math.min(300,font.width(plain(text))+14));
      desiredWidth=Math.min(desiredWidth,w-8);
      int textHeight=0;
      for(String text:paragraphs) textHeight+=font.split(net.minecraft.network.chat.Component.literal(plain(text)),Math.max(20,desiredWidth-14)).size()*12+5;
      chain.fit(depth,desiredWidth,Math.max(68,textHeight+46),w,h);
      var r = c.rect;
      var local = new ArrayList<GuideRichText.Link>();
      g.pose().pushPose();
      g.pose().translate(0, 0, 400 + depth * 10);
      g.fill(r.x() - 1, r.y() - 1, r.x() + r.width() + 1, r.y() + r.height() + 1, 0xff887954);
      g.fill(r.x(), r.y(), r.x() + r.width(), r.y() + r.height(), 0xff102c32);
      String title = article.has("title") ? article.get("title").getAsString() : "Loading…";
      g.drawString(
          font,
          font.plainSubstrByWidth(title, r.width() - 24),
          r.x() + 7,
          r.y() + 7,
          InspectionTheme.GOLD,
          false);
      int lit = (int) Math.ceil(c.progress(now) * 12);
      for (int n = 0; n < 12; n++) {
        double angle = n * Math.PI / 6;
        int px = r.x() + r.width() - 12 + (int) (5 * Math.sin(angle)),
            py = r.y() + 11 + (int) (5 * Math.cos(angle));
        g.fill(px, py, px + 1, py + 1, n < lit ? InspectionTheme.GOLD : 0xff42656a);
      }
      int y = r.y() + 23;
      for (var p : paragraphs) {
          y =
              GuideRichText.draw(
                      g,
                      font,
                      p,
                      r.x() + 7,
                      y,
                      r.width() - 14,
                      InspectionTheme.TEXT,
                      local,
                      r.y() + 22,
                      r.y() + r.height() - 23)
                  + 5;
          if (y >= r.y() + r.height() - 30) break;
        }
      g.drawString(
          font,
          c.pinned ? "Pinned · open title" : "Hold to pin · Esc",
          r.x() + 7,
          r.y() + r.height() - 15,
          InspectionTheme.MUTED,
          false);
      popupLinks.add(
          new GuideRichText.Link(r.x() + 6, r.y() + 4, r.width() - 30, 15, c.key, title));
      popupLinks.addAll(local);
      g.pose().popPose();
      if(c.pinned) { final int child=depth+1; GuideRichText.hoveredLink(local,mx,my).ifPresent(l -> chain.hover(child,l.key(),l.rect(),w,h,now)); }
    }
  }

  private static String plain(String text) { return text.replaceAll("\\[\\[[^|]+\\|([^\\]]+)\\]\\]", "$1"); }

  public boolean click(double x, double y) {
    for (int i = popupLinks.size() - 1; i >= 0; i--) {
      var link = popupLinks.get(i);
      if (link.contains(x, y)) {
        open.accept(link.key());
        chain.clear();
        return true;
      }
    }
    return chain.cards().stream().anyMatch(c -> c.rect.contains(x, y));
  }

  public boolean pop() {
    return chain.pop();
  }

  public void clear() {
    chain.clear();
  }
}
