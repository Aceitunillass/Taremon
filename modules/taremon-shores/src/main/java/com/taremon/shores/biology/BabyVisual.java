package com.taremon.shores.biology;

import com.taremon.shores.ecology.ShoreMorph;
import java.util.Locale;

/** Explicit Morph mapping; dimensions in blocks, native model units in sixteenths. */
public final class BabyVisual {
  public record Asset(String name, float width, float height) {}

  public static Asset of(ShoreMorph m) {
    return switch (m) {
      case CLAM -> new Asset("clam", .375f, .1875f);
      case MUSSEL -> new Asset("mussel", .25f, .375f);
      case OYSTER -> new Asset("oyster", .4375f, .1875f);
      case URCHIN -> new Asset("urchin", .375f, .3125f);
      case RAZOR_LIMPET -> new Asset("razor_limpet", .5625f, .1875f);
      case TURBAN_SNAIL -> new Asset("turban_snail", .4375f, .25f);
      case SEA_SLUG -> new Asset("sea_slug", .4375f, .25f);
      case MUREX -> new Asset("murex", .5625f, .3125f);
      case HERMIT_CRAB -> new Asset("hermit_crab", .5625f, .25f);
      case CHONKY_SHRIMP -> new Asset("chonky_shrimp", .625f, .3125f);
      case MANTIS_SHRIMP -> new Asset("mantis_shrimp", .625f, .4375f);
      case PRAWN -> new Asset("prawn", .4375f, .25f);
      case CRAYFISH -> new Asset("crayfish", .5625f, .3125f);
    };
  }

  public static String model(ShoreMorph m, boolean baby, boolean corpse) {
    return (corpse ? "geo/carcass/" : "geo/")
        + (baby ? "baby/" + of(m).name() : m.model)
        + ".geo.json";
  }

  public static String skin(ShoreMorph m, boolean corpse, int phenotype) {
    String name = of(m).name();
    return "textures/entity/"
        + (corpse ? "carcass/" : "")
        + "baby/"
        + name
        + (m == ShoreMorph.MUREX && Math.floorMod(phenotype, 4) != 0
            ? "_" + Math.floorMod(phenotype, 4)
            : "")
        + ".png";
  }
}
