package com.taremon.shores.ecology;

import com.taremon.anchorlib.environmentmodule.ocean.Seawater;

/** Biological ranges in the SAME units as the ocean solver. Ranges are broad gameplay
 * envelopes for the represented ecotypes, not experimentally measured lethal limits.
 * Oxygen remains the existing normalized ecological resource (not dissolved mg/L).
 * Depth is actual water-column metres, never a fraction of an Anchor's extent. */
public final class EnvironmentalNiche {
  public record Range(double minimum, double preferredLow, double preferredHigh, double maximum) {
    public Range {
      if (!(minimum <= preferredLow && preferredLow <= preferredHigh && preferredHigh <= maximum))
        throw new IllegalArgumentException("unordered niche");
    }

    public double score(double value, double plasticity) {
      if (!Double.isFinite(value) || !Double.isFinite(plasticity)) return 0;
      double p = Math.max(.5, Math.min(1.5, plasticity));
      double lo = preferredLow - (preferredLow - minimum) * p,
          hi = preferredHigh + (maximum - preferredHigh) * p;
      if (value < lo || value > hi) return 0;
      if (value < preferredLow) return (value - lo) / Math.max(1e-9, preferredLow - lo);
      if (value > preferredHigh) return (hi - value) / Math.max(1e-9, hi - preferredHigh);
      return 1;
    }
  }

  public record Profile(Range temperatureC, Range salinity, Range depthMetres) {
    public double temperature(double normalized, double plasticity) {
      return temperatureC.score(Seawater.celsius(normalized), plasticity);
    }

    public double salt(double normalized, double plasticity) {
      return salinity.score(normalized * Seawater.SALINITY_SCALE, plasticity);
    }

    public double depth(double metres, double plasticity) {
      return depthMetres.score(metres, plasticity);
    }
  }

  public static Range range(double a, double b, double c, double d) {
    return new Range(a, b, c, d);
  }

  public static final Range MARINE = range(12, 28, 38, 50),
      ESTUARINE = range(0, 12, 36, 48),
      FRESH = range(0, 0, .5, 3);
  private static final Range COAST = range(0, 0, 20, 80),
      SHELF = range(0, 0, 80, 240),
      PELAGIC = range(0, 0, 240, 2000);
  private static final java.util.concurrent.ConcurrentHashMap<String, Profile> CACHE =
      new java.util.concurrent.ConcurrentHashMap<>();

  public static Profile of(String morph) {
    return CACHE.computeIfAbsent(morph, EnvironmentalNiche::profile);
  }

  private static Profile profile(String morph) {
    return switch (morph) {
      case "CLAM", "MUSSEL", "TURBAN_SNAIL", "HERMIT_CRAB", "SHORE_CRAB" ->
          new Profile(range(-2, 8, 24, 34), ESTUARINE, COAST);
      case "OYSTER" -> new Profile(range(0, 14, 28, 36), ESTUARINE, COAST);
      case "SEA_STAR", "SEA_CUCUMBER", "MUREX", "SEA_SLUG", "BORING_SPONGE" ->
          new Profile(range(-2, 8, 24, 32), MARINE, SHELF);
      case "URCHIN" -> new Profile(range(-2, 0, 8, 15), range(20, 35, 50, 60), COAST);
      case "RAZOR_LIMPET" -> new Profile(range(18, 28, 38, 42), range(30, 49, 65, 70), COAST);
      case "GULL" -> new Profile(range(-20, -2, 28, 42), ESTUARINE, COAST);
      case "CHONKY_SHRIMP" -> new Profile(range(4, 16, 28, 35), MARINE, COAST);
      case "MANTIS_SHRIMP" -> new Profile(range(14, 23, 29, 34), MARINE, range(0, 0, 30, 60));
      case "PRAWN" -> new Profile(range(2, 10, 24, 31), ESTUARINE, COAST);
      case "CRAYFISH" -> new Profile(range(0, 8, 22, 30), FRESH, range(0, 0, 8, 30));
      case "HAGFISH" -> new Profile(range(-2, 3, 14, 22), MARINE, range(0, 15, 240, 1200));
      case "BLUE_WHALE" -> new Profile(range(-2, 2, 24, 32), MARINE, PELAGIC);
      case "ZOOID_KRILL" -> new Profile(range(-2, 0, 12, 22), MARINE, PELAGIC);
      case "ZOOID_COPEPOD", "ZOOID_OSTRACOD", "ZOOID_SEA_BUTTERFLY" ->
          new Profile(range(-2, 6, 24, 32), MARINE, PELAGIC);
      case "SEAHORSE", "FORAGER_FISH", "STINGRAY", "REEF_ECHINODERM" ->
          new Profile(range(4, 16, 28, 34), MARINE, SHELF);
      case "DEEP_SEA_CUCUMBER", "DEEP_HAGFISH" ->
          new Profile(range(-2, 1, 8, 16), MARINE, range(20, 48, 2000, 6000));
      default -> new Profile(range(-2, 8, 26, 34), MARINE, SHELF);
    };
  }

  private EnvironmentalNiche() {}
}
