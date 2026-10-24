package com.taremon.shores.biology;

/** Existing tissue pool becomes waste and retained remains; all transfers conserve matter. */
public final class RemainsDecay {
  private RemainsDecay() {}

  public record Transfer(double mass, double detritus, double abiotic) {}

  public static Transfer decay(double mass, double initial, double elapsed) {
    double floor = initial * .25;
    double processed =
        Math.min(
            Math.max(0, (mass - floor) / .9), Math.max(0, mass) * .0003 * Math.max(0, elapsed));
    return new Transfer(mass - processed * .9, processed * .6, processed * .3);
  }

  public static boolean skeleton(double mass, double initial) {
    return initial > 0 && mass <= initial * .25 + 1e-10;
  }

  public static long year(int dayLength) {
    return 360L * Math.max(20, dayLength);
  }

  public static boolean part(long seed, int index) {
    long h = seed + index * 0x9e3779b97f4a7c15L;
    h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
    return index == 0 || Math.floorMod(h ^ (h >>> 27), 5) != 0;
  }
}
