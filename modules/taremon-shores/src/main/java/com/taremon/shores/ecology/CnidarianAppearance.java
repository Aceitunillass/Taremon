package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Existing A-Z phenotype expresses a palette and a pattern, without physiological effects. */
public final class CnidarianAppearance {
  private CnidarianAppearance() {}

  public static int palette(int allele) {
    return Math.floorMod(allele, 26) % 6;
  }

  public static int pattern(int allele) {
    return Math.floorMod(allele, 26) / 6 % 4;
  }

  public static boolean opal(String asset, boolean jelly, boolean baby) {
    return jelly && (asset.endsWith("polyp") || asset.endsWith("planula") || baby);
  }

  public static String texture(String asset, boolean jelly, boolean baby, int allele) {
    if (asset.equals("cnidarian_jellyfish"))
      return asset
          + "_v"
          + Math.floorMod(allele, 26)
          + (opal(asset, jelly, baby) ? "_opal" : "")
          + ".png";
    return asset
        + (opal(asset, jelly, baby) ? "_opal" : "_p" + palette(allele) + "_s" + pattern(allele))
        + ".png";
  }

  public static String description(boolean jelly, int allele) {
    if (jelly)
      return new String[] {
                "Aurelia moon",
                "Pacific nettle",
                "Black nettle",
                "Purple stripes",
                "Lions mane",
                "Egg yolk",
                "Spotted lagoon",
                "Flower hat",
                "Psychedelic deep sea",
                "Crimson bell",
                "Crown jelly",
                "Barrel jelly",
                "Golden dome"
              }
              [Math.floorMod(allele, 26) % 13]
          + (Math.floorMod(allele, 26) >= 13 ? " / cool banded" : " / natural");
    String[] names =
        jelly
            ? new String[] {
              "Lilac pearl",
              "Moon pearl",
              "Amber nettle",
              "Rose crystal",
              "Aquamarine",
              "Violet stripes"
            }
            : new String[] {
              "Copper twilight",
              "Green pink tips",
              "Ivory rose tips",
              "Red copper",
              "Olive cream",
              "Violet mint"
            };
    String[] patterns = {"gradient", "bands", "tip accents", "speckles"};
    return names[palette(allele)] + " / " + patterns[pattern(allele)];
  }
}
