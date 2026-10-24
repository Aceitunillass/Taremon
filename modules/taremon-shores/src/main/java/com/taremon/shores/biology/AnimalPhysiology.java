package com.taremon.shores.biology;

import com.taremon.shores.ecology.EcosystemData;

/** Simulation-day physiology. These are gameplay calibrations, not literal mg/L thresholds. */
public final class AnimalPhysiology {
  public record Profile(
      double basal,
      double hungerPerDay,
      double criticalOxygen,
      double anoxiaGraceDays,
      double depletedDays) {}

  public static final Profile BIVALVE = new Profile(.06, .04, .06, 1.5, 3),
      GASTROPOD = new Profile(.20, .08, .08, .75, 2),
      URCHIN = new Profile(.25, .15, .15, .35, 1.5),
      CRAB = new Profile(.35, .09, .08, .40, 1.5),
      SHRIMP = new Profile(.45, .12, .10, .25, 1),
      FISH = new Profile(.60, .20, .12, .15, .75),
      HAGFISH = new Profile(.12, .07, .05, 2, 3),
      ECHINODERM = new Profile(.22, .12, .10, .50, 2),
      JELLY = new Profile(.20, .12, .06, 1.25, 2),
      SESSILE = new Profile(.16, .09, .06, 1.5, 3),
      SPONGE = new Profile(.15, .08, .05, 1.5, 3),
      GULL = new Profile(.55, .15, .12, .10, 1),
      WHALE = new Profile(.40, .15, .06, .15, 2);

  private AnimalPhysiology() {}

  public static Profile of(String morph) {
    if (morph.startsWith("ZOOID_")) return JELLY;
    return switch (morph) {
      case "CLAM", "MUSSEL", "OYSTER", "RAZOR_LIMPET" -> BIVALVE;
      case "MOLLUSK", "MUREX", "TURBAN_SNAIL", "SEA_SLUG" -> GASTROPOD;
      case "URCHIN" -> URCHIN;
      case "HERMIT_CRAB", "SHORE_CRAB" -> CRAB;
      case "CHONKY_SHRIMP", "MANTIS_SHRIMP", "PRAWN", "CRAYFISH" -> SHRIMP;
      case "HAGFISH", "DEEP_HAGFISH" -> HAGFISH;
      case "STARFISH", "SEA_STAR", "SEA_CUCUMBER", "DEEP_SEA_CUCUMBER", "REEF_ECHINODERM" ->
          ECHINODERM;
      case "ANEMONE", "BARNACLE_COLONY" -> SESSILE;
      case "BORING_SPONGE" -> SPONGE;
      case "GULL" -> GULL;
      case "BLUE_WHALE" -> WHALE;
      case "JELLYFISH", "COPEPOD", "KRILL", "SEA_BUTTERFLY", "SALP" -> JELLY;
      default -> FISH;
    };
  }

  public static double day(EcosystemData.Anchor a) {
    return a != null && a.solar() != null
        ? a.solar().dayLength()
        : com.taremon.anchorlib.environmentmodule.sky.LocalSunConfig.DAY_LENGTH.get();
  }

  public static double deficit(Profile p, double oxygen, double tolerance) {
    return CellResources.clamp(1 - oxygen * Math.max(.01, tolerance) / p.criticalOxygen);
  }

  public static double exposure(double previous, double dt, double deficit) {
    return Math.max(0, previous + dt * (deficit > 0 ? deficit * deficit : -2));
  }

  public static double maintenance(Profile p, double hunger, boolean resting, double deficit) {
    double x = CellResources.clamp((hunger - .5) / .5);
    return p.basal
        * (1 - .60 * x * x * (3 - 2 * x))
        * (resting ? .70 : 1)
        * (1 - .65 * CellResources.clamp(deficit));
  }

  public static double hunger(Profile p, double dt, double day, double metabolism) {
    return dt / day * p.hungerPerDay / Math.max(.01, metabolism);
  }

  public static boolean depleted(double reserve) {
    return reserve <= 1e-8;
  }

  public static boolean resting(String action) {
    return action.contains("REST")
        || action.contains("RETRACT")
        || action.equals("SLEEP")
        || action.equals("RECOVER");
  }
}
