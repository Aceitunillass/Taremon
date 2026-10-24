package com.taremon.shores.biology;

import com.taremon.shores.ecology.EnvironmentalNiche;

/** Reference ecotypes, deliberately broad envelopes; light remains the generated local scalar. */
public enum AlgalMorph implements com.taremon.anchorlib.identity.Morph {
  ULVA(
      "Ulva",
      0x65BF79,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(-2, 8, 26, 35),
          EnvironmentalNiche.range(0, 10, 38, 55),
          EnvironmentalNiche.range(0, 0, 12, 40)),
      .12),
  FUCUS(
      "Fucus",
      0x9F7537,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(-2, 6, 20, 30),
          EnvironmentalNiche.range(5, 18, 35, 45),
          EnvironmentalNiche.range(0, 0, 4, 15)),
      .18),
  PALMARIA(
      "Palmaria",
      0xB24B66,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(-2, 6, 15, 23),
          EnvironmentalNiche.range(15, 23, 34, 50),
          EnvironmentalNiche.range(0, 0, 16, 40)),
      .06),
  CODIUM(
      "Codium", 0x6D9861,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(1, 10, 24, 31),
          EnvironmentalNiche.range(12, 24, 37, 48),
          EnvironmentalNiche.range(0, 0, 12, 30)), .10),
  DICTYOTA(
      "Dictyota", 0xB59462,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(5, 14, 26, 34),
          EnvironmentalNiche.range(15, 26, 38, 48),
          EnvironmentalNiche.range(0, 1, 18, 40)), .10),
  CORALLINA(
      "Corallina", 0xC18B9F,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(-2, 8, 22, 30),
          EnvironmentalNiche.range(12, 23, 37, 48),
          EnvironmentalNiche.range(0, 0, 12, 25)), .08),
  CLADOPHORA(
      "Cladophora turf", 0x82A76A,
      new EnvironmentalNiche.Profile(
          EnvironmentalNiche.range(-2, 8, 26, 35),
          EnvironmentalNiche.range(0, 10, 38, 55),
          EnvironmentalNiche.range(0, 0, 10, 30)), .10);

  private static final AlgalMorph[] NETWORK = values();
  public static int count() { return NETWORK.length; }
  public static AlgalMorph network(int ordinal) {
    if (ordinal < 0 || ordinal >= NETWORK.length) throw new IllegalArgumentException("Invalid algal morph");
    return NETWORK[ordinal];
  }

  /** Broad game storage/retention traits, not measured species constants. */
  public double reserveFraction() {
    return switch (this) {
      case ULVA -> .22;
      case FUCUS, CORALLINA -> .35;
      case PALMARIA, CODIUM -> .30;
      case DICTYOTA, CLADOPHORA -> .25;
    };
  }
  public double moistureRetention() {
    return switch (this) {
      case ULVA, PALMARIA -> .8;
      case FUCUS -> 1.6;
      case CODIUM, CLADOPHORA -> 1.0;
      case DICTYOTA -> .7;
      case CORALLINA -> 1.3;
    };
  }
  private static final com.taremon.anchorlib.biology.organism.CreatureCapabilities TRAITS =
      com.taremon.anchorlib.biology.organism.CreatureCapabilities.of(
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.COLLECTIVE,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.COLONIAL,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SESSILE,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.PHOTOSYNTHETIC);

  public String id() {
    return "taremon_shores:" + name().toLowerCase(java.util.Locale.ROOT);
  }

  public com.taremon.anchorlib.identity.Guild guild() {
    return com.taremon.shores.ecology.ShoreGuilds.MACROALGAE;
  }

  public String displayName() {
    return label;
  }

  public long capabilities() {
    return TRAITS.bits();
  }

  public com.taremon.anchorlib.biology.organism.CreatureCapabilities traits() {
    return TRAITS;
  }

  public final String label;
  public final int pigment;
  public final EnvironmentalNiche.Profile niche;
  public final double lightSaturation;

  AlgalMorph(String label, int pigment, EnvironmentalNiche.Profile niche, double light) {
    this.label = label;
    this.pigment = pigment;
    this.niche = niche;
    lightSaturation = light;
  }

  public static AlgalMorph saved(String value) {
    try {
      return valueOf(value);
    } catch (IllegalArgumentException ex) {
      return ULVA;
    }
  }

  public double light(double value) {
    return CellResources.clamp(value / lightSaturation);
  }

  public boolean support(long mask) {
    long hard =
        com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CONSOLIDATED.bit
            | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.ROUGH.bit
            | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CALCAREOUS.bit
            | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.BIOGENIC.bit;
    return this == ULVA || (mask & hard) != 0;
  }

  public int color(double health, int variant) {
    if (this == ULVA) {
      if (variant == 0) return BiologyVisuals.vegetation(health);
      int[] greens = {0x65BF79, 0x87B960, 0x4B9974, 0xA3CA75, 0x659D59, 0x7AB8A0};
      return BiologyVisuals.lerp(0x8A6944, greens[Math.floorMod(variant, greens.length)], health);
    }
    if (ordinal() >= CODIUM.ordinal()) {
      int[] palette = switch (this) {
        case CODIUM -> new int[]{0x6D9861,0x879D62,0x588E7A,0x829C81,0x78904D,0x5C8D68};
        case DICTYOTA -> new int[]{0xB59462,0xB7A36B,0x9C9071,0xAA845A,0x9CA99A,0xB0A081};
        case CLADOPHORA -> new int[]{0x82A76A,0x6E9A73,0x99AD70,0x7FAD8A,0xA1B87A,0x799856};
        case CORALLINA -> new int[]{0xC18B9F,0xAA8BBA,0xBD9290,0xD1A4AF,0xAB7C99,0xBE9FAF};
        default -> throw new IllegalStateException();
      };
      return BiologyVisuals.lerp(0x796957, palette[Math.floorMod(variant,palette.length)], health);
    }
    int healthy =
        BiologyVisuals.lerp(
            pigment, variant % 2 == 0 ? 0xD1C880 : 0x64384F, .04 * Math.floorMod(variant, 6));
    return BiologyVisuals.lerp(0x654C36, healthy, health);
  }
}
