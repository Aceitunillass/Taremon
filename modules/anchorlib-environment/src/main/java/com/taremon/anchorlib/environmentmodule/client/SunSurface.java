package com.taremon.anchorlib.environmentmodule.client;

/** Tiny immutable 32-frame atlas. Phase color is applied to neutral texels, preserving platinum/purple. */
public final class SunSurface {
  private SunSurface() {}

  public static int frame(double ticks) {
    return (int) Math.floorMod((long) Math.floor(ticks / 3), 32);
  }

  public static int grayscale(int x, int y, int frame) {
    double t = frame * Math.PI / 16;
    double vein = Math.sin(x * 1.8 + y * 1.15 + t) + .55 * Math.sin(x * .7 - y * 2.2 - t);
    int hash = (x * 73 + y * 151 + 19) & 255;
    double base = .72 + .18 * (.5 + .5 * Math.sin(vein * 2 + t * .5));
    double glitter = hash % 4 == 0 ? .09 * Math.sin(t + hash) : .02 * Math.sin(t + hash);
    return (int) Math.round(Math.clamp(base + glitter, .55, 1) * 255);
  }

  public static int flare(int x, int y, int frame) {
    int hash = (x * 73 + y * 151 + 19) & 255;
    double pulse = .5 + .5 * Math.sin(frame * Math.PI / 16 + hash);
    return hash % 5 == 0 ? (int) Math.round((.3 + .7 * pulse) * 255) : 0;
  }
}
