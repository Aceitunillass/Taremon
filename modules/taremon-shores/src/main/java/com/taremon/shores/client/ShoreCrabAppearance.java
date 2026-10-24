package com.taremon.shores.client;

/** Genome-selected presentation traits only; never feeding, physiology or perception. */
public final class ShoreCrabAppearance {
  private ShoreCrabAppearance() {}

  public static boolean translucent(int allele) {
    int a = Math.floorMod(allele, 26);
    return a == 20 || a == 21;
  }
}
