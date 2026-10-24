package com.taremon.anchorlib.inspection.client;

import java.util.*;
import java.util.regex.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class GuideRichText {
  private static final Pattern TOKEN = Pattern.compile("\\[\\[([^|\\]]+)\\|([^\\]]+)\\]\\]");

  public record Link(int x, int y, int width, int height, String key, String label, boolean tooltip) {
    public Link(int x, int y, int width, int height, String key, String label) { this(x,y,width,height,key,label,true); }
    public static Link navigation(int x, int y, int width, int height, String key, String label) { return new Link(x,y,width,height,key,label,false); }
    public boolean contains(double px, double py) {
      return px >= x && px < x + width && py >= y && py < y + height;
    }

    public TooltipChain.Rect rect() {
      return new TooltipChain.Rect(x, y, width, height);
    }
  }

  public static Optional<Link> hoveredLink(List<Link> links,double x,double y) {
    return links.stream().filter(l -> l.tooltip() && l.contains(x,y)).findFirst();
  }

  public static int draw(
      GuiGraphics g,
      Font font,
      String text,
      int x,
      int y,
      int width,
      int color,
      List<Link> links,
      int minY,
      int maxY) {
    var matcher = TOKEN.matcher(text);
    int end = 0, cx = x, cy = y;
    while (true) {
      boolean found = matcher.find();
      String plain = text.substring(end, found ? matcher.start() : text.length());
      var pos = chunk(g, font, plain, "", x, cx, cy, width, color, links, minY, maxY);
      cx = pos[0];
      cy = pos[1];
      if (!found) break;
      String key = matcher.group(1);
      if (!key.contains(":")) key = "term:" + key;
      pos =
          chunk(
              g,
              font,
              matcher.group(2),
              key,
              x,
              cx,
              cy,
              width,
              InspectionTheme.GOLD,
              links,
              minY,
              maxY);
      cx = pos[0];
      cy = pos[1];
      end = matcher.end();
    }
    return cy + 13;
  }

  private static int[] chunk(
      GuiGraphics g,
      Font f,
      String text,
      String key,
      int left,
      int x,
      int y,
      int width,
      int color,
      List<Link> links,
      int minY,
      int maxY) {
    for (String token : text.split("(?<=\\s)|(?=\\s)")) {
      if (token.isEmpty()) continue;
      if (token.equals("\n")) {
        x = left;
        y += 12;
        continue;
      }
      if (x + f.width(token) > left + width && x > left) {
        x = left;
        y += 12;
      }
      String remaining = token;
      while (!remaining.isEmpty()) {
        String part = f.plainSubstrByWidth(remaining, Math.max(1, left + width - x));
        if (part.isEmpty()) {
          if (x > left) {
            x = left;
            y += 12;
            continue;
          }
          // A glyph wider than the entire column cannot fit on the next line either.
          // Consume one whole Unicode code point so tiny/clipped tooltips still terminate.
          part = remaining.substring(0, Character.charCount(remaining.codePointAt(0)));
        }
        int w = f.width(part);
        if (y >= minY && y + 10 <= maxY) {
          g.drawString(f, part, x, y, color, false);
          if (!key.isEmpty() && !part.isBlank()) {
            g.fill(x, y + 9, x + w, y + 10, 0x667fbaa9);
            links.add(new Link(x, y, w, 11, key, part));
          }
        }
        x += w;
        remaining = remaining.substring(part.length());
        if (!remaining.isEmpty()) {
          x = left;
          y += 12;
        }
      }
    }
    return new int[] {x, y};
  }
}
