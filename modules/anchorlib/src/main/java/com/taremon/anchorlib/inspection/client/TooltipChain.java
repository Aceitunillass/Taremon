package com.taremon.anchorlib.inspection.client;

import java.util.*;

/** Pure bounded dwell/branch model, independent of rendering and simulation time. */
public final class TooltipChain {
  public static final long PIN_MILLIS = 2500, LEAVE_GRACE = 240;
  public static final int MAX_DEPTH = 8;

  public record Rect(int x, int y, int width, int height) {
    public boolean contains(double px, double py) {
      return px >= x && px < x + width && py >= y && py < y + height;
    }
  }

  public static final class Card {
    public final String key;
    public Rect anchor;
    public Rect rect;
    public final long since;
    long lastInside;
    public boolean pinned;

    Card(String key, Rect a, Rect r, long t) {
      this.key = key;
      anchor = a;
      rect = r;
      since = t;
      lastInside = t;
    }

    public double progress(long now) {
      return Math.min(1, Math.max(0, (now - since) / (double) PIN_MILLIS));
    }
  }

  private final List<Card> cards = new ArrayList<>();

  public List<Card> cards() {
    return Collections.unmodifiableList(cards);
  }

  public void hover(int depth, String key, Rect anchor, int w, int h, long now) {
    if (depth < 0
        || depth >= MAX_DEPTH
        || depth > cards.size()
        || depth > 0 && !cards.get(depth - 1).pinned) return;
    if (depth < cards.size() && cards.get(depth).key.equals(key)) {
      cards.get(depth).anchor = anchor;
      cards.get(depth).lastInside = now;
      return;
    }
    while (cards.size() > depth) cards.remove(cards.size() - 1);
    int width = Math.min(236, Math.max(64, w - 8)), height = Math.min(184, Math.max(40, h - 8));
    int x = anchor.x + anchor.width + 5;
    if (x + width > w - 4) x = anchor.x - width - 5;
    x = Math.max(4, Math.min(w - width - 4, x));
    int y = Math.max(4, Math.min(h - height - 4, anchor.y));
    cards.add(new Card(key, anchor, new Rect(x, y, width, height), now));
  }

  public void fit(int depth, int requestedWidth, int requestedHeight, int w, int h) {
    if (depth < 0 || depth >= cards.size()) return;
    var card = cards.get(depth);
    int width = Math.max(40,Math.min(requestedWidth,w-8));
    int height = Math.max(40,Math.min(requestedHeight,h-8));
    int x = card.anchor.x()+card.anchor.width()+5;
    if (x+width>w-4) x=card.anchor.x()-width-5;
    x=Math.max(4,Math.min(w-width-4,x));
    int y=Math.max(4,Math.min(h-height-4,card.anchor.y()));
    card.rect=new Rect(x,y,width,height);
  }

  public void tick(double x, double y, long now) {
    for (int i = 0; i < cards.size(); i++) {
      var c = cards.get(i);
      boolean inside = c.anchor.contains(x, y);
      for (int j = i; j < cards.size(); j++)
        inside |= cards.get(j).rect.contains(x, y) || cards.get(j).anchor.contains(x, y);
      if (inside) {
        c.lastInside = now;
        if (c.progress(now) >= 1) c.pinned = true;
      } else if (now - c.lastInside > LEAVE_GRACE) {
        while (cards.size() > i) cards.remove(cards.size() - 1);
        break;
      }
    }
  }

  public boolean pop() {
    if (cards.isEmpty()) return false;
    cards.remove(cards.size() - 1);
    return true;
  }

  public void clear() {
    cards.clear();
  }
}
