package com.taremon.anchorlib.environmentmodule.sky;

/** Clock-derived visual strike only. No Entity, damage, fire, conversions, or server game events. */
public final class LocalLightning {
  public record Strike(
      long sequence, long seed, double age, boolean multiple, double length, int branches) {
    public double flash() {
      double a = multiple && age >= 5 ? age - 5 : age;
      return a < 0 || a >= 10 ? 0 : a < 3 ? 1 : (10 - a) / 7.;
    }

    public boolean visible() {
      return age >= 0 && age < (multiple ? 15 : 10);
    }
  }

  public static long mix(long n) {
    n = (n ^ (n >>> 30)) * 0xbf58476d1ce4e5b9L;
    n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
    return n ^ (n >>> 31);
  }

  public static Strike at(long seed, double ticks) {
    long seq = (long) Math.floor(ticks / 400);
    long h = mix(seed ^ seq), start = seq * 400 + 100 + Math.floorMod(h, 200);
    if (ticks < start) {
      seq--;
      h = mix(seed ^ seq);
      start = seq * 400 + 100 + Math.floorMod(h, 200);
    }
    return new Strike(
        seq,
        h,
        ticks - start,
        Math.floorMod(h >>> 8, 100) < 15,
        6 + Math.floorMod(h >>> 16, 7),
        1 + (int) Math.floorMod(h >>> 24, 3));
  }

  private LocalLightning() {}
}
