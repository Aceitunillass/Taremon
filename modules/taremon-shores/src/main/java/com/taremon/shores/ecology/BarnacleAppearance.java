package com.taremon.shores.ecology;

/** Cosmetic A-Z silhouettes only. None of these labels modifies settlement, diet or habitat. */
public final class BarnacleAppearance {
  private static final String[] NAMES = {
    "Ivory acorn",
    "Crimson fan",
    "Golden fan",
    "Rose fan",
    "Violet fan",
    "Intertidal chalk",
    "Intertidal sandstone",
    "Intertidal ribbed",
    "Intertidal slate",
    "Intertidal weathered",
    "Stalked ivory",
    "Stalked ochre",
    "Stalked rose plates",
    "Stalked dark plates",
    "Stalked banded",
    "Crown ivory",
    "Crown ridged",
    "Crown sandstone",
    "Crown slate",
    "Crown weathered",
    "Drifting white plates",
    "Drifting pearl",
    "Drifting copper stalk",
    "Drifting banded",
    "Drifting slate plates",
    "Drifting rose plates"
  };

  public static String description(int allele) {
    return NAMES[Math.floorMod(allele, NAMES.length)];
  }

  private BarnacleAppearance() {}
}
