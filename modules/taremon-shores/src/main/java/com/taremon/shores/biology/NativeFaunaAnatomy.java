package com.taremon.shores.biology;

/** Native anatomy and species-specific remains atlas selection. */
public final class NativeFaunaAnatomy {
  private NativeFaunaAnatomy() {}

  /** Full native fin/crest envelope, separate from narrow solid-body collision. */
  public static double renderMargin(com.taremon.shores.fauna.FaunaMorph morph, boolean baby) {
    return switch (morph) {
      case BLUE_WHALE -> baby ? 1.5 : 3;
      case STINGRAY -> 1;
      case DEEP_HAGFISH -> baby ? .5 : 1;
      default -> 0;
    };
  }

  /** Native body-slab heights, shared by colony and riding contact points. */
  public static double whaleDorsalHeight(boolean baby, double localZ) {
    double z = localZ * 16;
    int y = baby ? (z < -4 ? 16 : 15) : (z < -4 ? 30 : z < 16 ? 28 : 24);
    return y / 16. + 1 / 256.;
  }

  private static final java.util.Set<String> ANATOMICAL = readAnatomical();

  private static java.util.Set<String> readAnatomical() {
    try (var in =
        new java.io.InputStreamReader(
            java.util.Objects.requireNonNull(
                NativeFaunaAnatomy.class.getResourceAsStream(
                    "/assets/taremon_shores/biology/anatomical_remains.json")))) {
      var out = new java.util.HashSet<String>();
      for (var v : com.google.gson.JsonParser.parseReader(in).getAsJsonArray())
        out.add(v.getAsString());
      return java.util.Set.copyOf(out);
    } catch (Exception ex) {
      throw new IllegalStateException("Missing anatomical remains atlas manifest", ex);
    }
  }

  public static boolean hasOwnRemainsAtlas(String key) {
    return ANATOMICAL.contains(key)
        || java.util.Set.of(
                "gull",
                "gull_baby",
                "forager_fish",
                "forager_fish_baby",
                "hagfish",
                "hagfish_baby",
                "deep_hagfish",
                "deep_hagfish_baby",
                "blue_whale",
                "blue_whale_baby",
                "stingray",
                "stingray_baby",
                "bivalve_body",
                "razor_limpet_body",
                "soft_gastropod_body")
            .contains(key);
  }
}
